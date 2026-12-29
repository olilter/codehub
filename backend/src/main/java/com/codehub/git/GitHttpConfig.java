package com.codehub.git;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.config.CodeHubProperties;
import com.codehub.entity.Repo;
import com.codehub.entity.User;
import com.codehub.mapper.RepoMapper;
import com.codehub.mapper.UserMapper;
import com.codehub.security.PermissionService;
import com.codehub.security.RepoRole;
import com.codehub.service.AuthService;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.eclipse.jgit.http.server.GitServlet;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.RepositoryBuilder;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.transport.ReceivePack;
import org.eclipse.jgit.transport.resolver.ReceivePackFactory;
import org.eclipse.jgit.transport.resolver.RepositoryResolver;
import org.eclipse.jgit.transport.resolver.ServiceNotAuthorizedException;
import org.eclipse.jgit.transport.resolver.ServiceNotEnabledException;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Git Smart HTTP 协议接入：
 * 直连后端为 http://host:8080/git/{owner}/{repo}.git；
 * 开发模式下前端页面展示 http://localhost:5173/git/...，由 Vite 代理 /git 转发到 8080，二者等价。
 * Basic认证复用平台账号；公开仓库允许匿名读（clone/fetch），私有仓库读需成员，
 * 推送(receive-pack)要求DEVELOPER及以上，且默认分支禁止删除与非快进强推。
 */
@Configuration
@RequiredArgsConstructor
public class GitHttpConfig {
    private final CodeHubProperties props;
    private final AuthService authService;
    private final UserMapper userMapper;
    private final RepoMapper repoMapper;
    private final PermissionService permissionService;

    static final String ATTR_USER = "codehub.git.user";
    static final String ATTR_REPO = "codehub.git.repo";

    /** Git Basic 认证失败限流：单 IP 5 分钟窗口最多 20 次失败，防口令爆破 */
    private static final int GIT_AUTH_MAX_FAILS = 20;
    private static final long GIT_AUTH_WINDOW_MS = 300_000L;
    private final Map<String, Deque<Long>> authFails = new ConcurrentHashMap<>();

    private boolean authRateLimited(String ip, long now) {
        Deque<Long> window = authFails.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > GIT_AUTH_WINDOW_MS) {
                window.pollFirst();
            }
            return window.size() >= GIT_AUTH_MAX_FAILS;
        }
    }

    private void recordAuthFail(String ip, long now) {
        Deque<Long> window = authFails.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (window) {
            window.addLast(now);
        }
        // 顺手清理过期 IP，防表只增不删占内存
        if (!authFails.isEmpty()) {
            Iterator<Map.Entry<String, Deque<Long>>> it = authFails.entrySet().iterator();
            while (it.hasNext()) {
                Deque<Long> d = it.next().getValue();
                synchronized (d) {
                    while (!d.isEmpty() && now - d.peekFirst() > GIT_AUTH_WINDOW_MS) d.pollFirst();
                    if (d.isEmpty()) it.remove();
                }
            }
        }
    }

    @Bean
    public FilterRegistrationBean<Filter> gitBasicAuthFilter() {
        FilterRegistrationBean<Filter> bean = new FilterRegistrationBean<>();
        bean.setFilter(new Filter() {
            @Override
            public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                    throws IOException, ServletException {
                HttpServletRequest req = (HttpServletRequest) request;
                HttpServletResponse res = (HttpServletResponse) response;
                String header = req.getHeader("Authorization");
                User user = null;
                boolean badCredential = false;
                if (header != null && header.startsWith("Basic ")) {
                    String ip = req.getRemoteAddr();
                    long now = System.currentTimeMillis();
                    if (authRateLimited(ip, now)) {
                        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        res.setHeader("WWW-Authenticate", "Basic realm=\"CodeHub Git\", error=\"too_many_failed_attempts\"");
                        return;
                    }
                    try {
                        String decoded = new String(Base64.getDecoder().decode(header.substring(6)),
                                StandardCharsets.UTF_8);
                        int idx = decoded.indexOf(':');
                        if (idx > 0) {
                            user = authService.authenticate(decoded.substring(0, idx), decoded.substring(idx + 1));
                        }
                        if (user == null) {
                            badCredential = true;
                            recordAuthFail(ip, now);
                        }
                    } catch (IllegalArgumentException ignored) {
                        badCredential = true;
                    }
                }
                // 携带了 Basic 凭证但校验失败：直接 401 重输，不再降级按匿名继续
                if (badCredential && user == null) {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setHeader("WWW-Authenticate", "Basic realm=\"CodeHub Git\"");
                    return;
                }
                // 未带凭证的匿名请求放行到协议层：公开仓库可读，私有仓库/推送由 resolver 与 ReceivePackFactory 拒绝
                if (user == null) {
                    res.setHeader("WWW-Authenticate", "Basic realm=\"CodeHub Git\"");
                } else {
                    req.setAttribute(ATTR_USER, user);
                }
                chain.doFilter(request, response);
            }
        });
        bean.addUrlPatterns("/git/*");
        bean.setOrder(1);
        return bean;
    }

    @Bean
    public ServletRegistrationBean<GitServlet> gitServlet() {
        GitServlet servlet = new GitServlet();

        servlet.setRepositoryResolver(new RepositoryResolver<HttpServletRequest>() {
            @Override
            public Repository open(HttpServletRequest req, String name)
                    throws ServiceNotAuthorizedException, ServiceNotEnabledException {
                // name 形如 owner/repo.git
                String path = name.endsWith(".git") ? name.substring(0, name.length() - 4) : name;
                String[] parts = path.split("/");
                if (parts.length != 2) {
                    throw new ServiceNotEnabledException("仓库地址格式: /git/{owner}/{repo}.git");
                }
                User owner = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, parts[0]));
                Repo repo = owner == null ? null : repoMapper.selectOne(Wrappers.<Repo>lambdaQuery()
                        .eq(Repo::getOwnerId, owner.getId()).eq(Repo::getName, parts[1]));
                User current = (User) req.getAttribute(ATTR_USER);
                // 不存在与无权统一报错，避免探测私有仓库存在性
                if (repo == null) {
                    throw new ServiceNotAuthorizedException("仓库不存在或无权访问");
                }
                RepoRole role = permissionService.resolveRole(current == null ? null : current.getId(), repo);
                if (role == null) {
                    throw new ServiceNotAuthorizedException("仓库不存在或无权访问");
                }
                req.setAttribute(ATTR_REPO, repo);
                try {
                    return new RepositoryBuilder()
                            .setGitDir(props.resolveRepoDir(repo.getDiskPath()))
                            .setMustExist(true).build();
                } catch (IOException e) {
                    throw new ServiceNotEnabledException("仓库不可用");
                }
            }
        });

        servlet.setReceivePackFactory(new ReceivePackFactory<HttpServletRequest>() {
            @Override
            public ReceivePack create(HttpServletRequest req, Repository db)
                    throws ServiceNotAuthorizedException, ServiceNotEnabledException {
                User current = (User) req.getAttribute(ATTR_USER);
                Repo repo = (Repo) req.getAttribute(ATTR_REPO);
                RepoRole role = permissionService.resolveRole(current == null ? null : current.getId(), repo);
                if (role == null || !role.covers(RepoRole.DEVELOPER)) {
                    throw new ServiceNotAuthorizedException("推送需要 DEVELOPER 及以上角色");
                }
                ReceivePack rp = new ReceivePack(db);
                rp.setRefLogIdent(new org.eclipse.jgit.lib.PersonIdent(
                        current.getNickname(), current.getUsername() + "@codehub.local"));
                // 与网页端对等：默认分支禁止删除、禁止非快进强推
                rp.setPreReceiveHook((pack, commands) -> {
                    String defaultRef = Constants.R_HEADS + repo.getDefaultBranch();
                    for (ReceiveCommand cmd : commands) {
                        if (!cmd.getRefName().equals(defaultRef)) {
                            continue;
                        }
                        if (cmd.getType() == ReceiveCommand.Type.DELETE) {
                            cmd.setResult(ReceiveCommand.Result.REJECTED_OTHER_REASON,
                                    "默认分支 " + repo.getDefaultBranch() + " 禁止删除");
                        } else if (cmd.getType() == ReceiveCommand.Type.UPDATE_NONFASTFORWARD) {
                            cmd.setResult(ReceiveCommand.Result.REJECTED_OTHER_REASON,
                                    "默认分支 " + repo.getDefaultBranch() + " 禁止强制推送（非快进更新）");
                        }
                    }
                });
                return rp;
            }
        });

        ServletRegistrationBean<GitServlet> bean = new ServletRegistrationBean<>(servlet, "/git/*");
        bean.setLoadOnStartup(1);
        return bean;
    }
}