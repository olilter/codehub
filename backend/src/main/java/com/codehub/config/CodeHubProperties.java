package com.codehub.config;

import com.codehub.common.BizException;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.io.File;

@Data
@ConfigurationProperties(prefix = "codehub")
public class CodeHubProperties {
    private String repoRoot;
    private Jwt jwt = new Jwt();

    /** 解析裸仓库目录并确认未逃逸出存储根（防 disk_path 被改成绝对路径或 ../） */
    public File resolveRepoDir(String diskPath) {
        File root = new File(repoRoot).getAbsoluteFile();
        File dir;
        java.nio.file.Path normalized;
        try {
            dir = new File(root, diskPath).getAbsoluteFile();
            normalized = dir.toPath().normalize();
        } catch (java.nio.file.InvalidPathException e) {
            throw new BizException(500, "仓库数据异常，请联系管理员");
        }
        if (!normalized.startsWith(root.toPath().normalize())) {
            throw new BizException(500, "仓库数据异常，请联系管理员");
        }
        return dir;
    }

    @Data
    public static class Jwt {
        private String secret;
        private int expireHours = 24;
    }
}