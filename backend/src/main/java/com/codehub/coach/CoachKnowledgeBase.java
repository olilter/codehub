package com.codehub.coach;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Git 教学知识库 + BM25 检索（RAG 的 R）。
 * 知识块人工整理自新手指引与平台文档，启动时加载并建倒排索引。
 * 中文按字符二元组（bigram）切分、英文按小写单词切分，无需分词器依赖；
 * 标题与关键词权重 ×3。后续如需语义检索，可在同一接口下替换为向量实现。
 */
@Slf4j
@Component
public class CoachKnowledgeBase {

    public record Chunk(String id, String title, List<String> keywords, String content) {}
    public record Hit(Chunk chunk, double score) {}

    private static final double K1 = 1.5;
    private static final double B = 0.75;
    /** 低阈值：停用词过滤后可能只剩高频词（如"分支"），IDF 低但仍是有效命中；噪声由相对截止与模型判断兜底 */
    private static final double MIN_SCORE = 0.6;
    private static final Pattern ASCII_WORD = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");
    /** 疑问/功能词二元组：出现在几乎所有问题里，对区分知识块没有信息量 */
    private static final Set<String> QUERY_STOPWORDS = Set.of(
            "什么", "么是", "是分", "怎么", "么样", "怎样", "如何", "为什", "请问",
            "我想", "帮我", "一下", "可以", "是不", "不是", "有没", "没有", "哪些", "哪个", "为嘛");

    private final List<Chunk> chunks = new ArrayList<>();
    private final List<Map<String, Integer>> termFreq = new ArrayList<>();
    private final List<Integer> docLen = new ArrayList<>();
    private final Map<String, Integer> docFreq = new HashMap<>();
    private double avgLen;

    public CoachKnowledgeBase(ObjectMapper objectMapper) {
        try (InputStream in = getClass().getResourceAsStream("/kb/git-coach.json")) {
            List<Chunk> loaded = objectMapper.readValue(in, new TypeReference<>() {});
            chunks.addAll(loaded);
        } catch (Exception e) {
            throw new IllegalStateException("加载 Git 教练知识库失败", e);
        }
        int total = 0;
        for (Chunk c : chunks) {
            Map<String, Integer> tf = new HashMap<>();
            List<String> titleTokens = tokenize(c.title());
            for (int i = 0; i < 3; i++) titleTokens.forEach(t -> tf.merge(t, 1, Integer::sum));
            for (String kw : c.keywords()) {
                List<String> kwTokens = tokenize(kw);
                for (int i = 0; i < 3; i++) kwTokens.forEach(t -> tf.merge(t, 1, Integer::sum));
            }
            tokenize(c.content()).forEach(t -> tf.merge(t, 1, Integer::sum));
            int len = tf.values().stream().mapToInt(Integer::intValue).sum();
            termFreq.add(tf);
            docLen.add(len);
            total += len;
            tf.keySet().forEach(t -> docFreq.merge(t, 1, Integer::sum));
        }
        avgLen = chunks.isEmpty() ? 1 : (double) total / chunks.size();
        log.info("Git 教练知识库已加载：{} 个知识块，词项 {} 个", chunks.size(), docFreq.size());
    }

    /** BM25 打分，返回至多 topK 个相关块（过滤低分噪声） */
    public List<Hit> search(String query, int topK) {
        Set<String> terms = new LinkedHashSet<>(tokenize(query));
        terms.removeAll(QUERY_STOPWORDS);
        if (terms.isEmpty()) return List.of();
        int n = chunks.size();
        List<Hit> hits = new ArrayList<>();
        for (int d = 0; d < n; d++) {
            double score = 0;
            Map<String, Integer> tf = termFreq.get(d);
            double norm = K1 * (1 - B + B * docLen.get(d) / avgLen);
            for (String t : terms) {
                int f = tf.getOrDefault(t, 0);
                if (f == 0) continue;
                int df = docFreq.getOrDefault(t, 0);
                double idf = Math.log(1 + (n - df + 0.5) / (df + 0.5));
                score += idf * f * (K1 + 1) / (f + norm);
            }
            if (score > 0) hits.add(new Hit(chunks.get(d), score));
        }
        hits.sort((a, b) -> Double.compare(b.score(), a.score()));
        if (hits.isEmpty() || hits.get(0).score() < MIN_SCORE) return List.of();
        double cutoff = Math.max(MIN_SCORE, hits.get(0).score() * 0.4);
        List<Hit> result = new ArrayList<>();
        for (Hit h : hits) {
            if (h.score() < cutoff || result.size() >= topK) break;
            result.add(h);
        }
        return result;
    }

    /** 中文 bigram + 英文小写单词（连字符词同时保留整体与拆分） */
    static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        String s = text.toLowerCase();
        Matcher m = ASCII_WORD.matcher(s);
        while (m.find()) {
            String w = m.group();
            tokens.add(w);
            if (w.indexOf('-') >= 0) {
                for (String p : w.split("-")) tokens.add(p);
            }
        }
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) {
                run.append(c);
            } else {
                flushCjk(run, tokens);
            }
        }
        flushCjk(run, tokens);
        return tokens;
    }

    private static void flushCjk(StringBuilder run, List<String> tokens) {
        int n = run.length();
        if (n == 1) {
            tokens.add(run.toString());
        } else {
            for (int i = 0; i + 1 < n; i++) tokens.add(run.substring(i, i + 2));
        }
        run.setLength(0);
    }
}