package com.fmeca.biz.standard.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fmeca.common.exception.BizException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 快照摘要工具（M6-02 从 StdPublishService 提取）。
 *
 * 与 M4 快照同一口径：先按存储格式序列化，再反序列化为 Map 做 key 排序规范化，
 * SHA-256 摘要。verify 校验时复现同一过程。
 */
public final class SnapshotDigest {

    private SnapshotDigest() {
    }

    /** key 排序规范化 JSON（比对/摘要前统一形态） */
    public static String canonical(ObjectMapper mapper, Object value) {
        try {
            return mapper.copy()
                    .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                    .writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new BizException("JSON_SERIALIZE_FAILED", "快照序列化失败");
        }
    }

    /** 按实际存储格式序列化 */
    public static String writeJson(ObjectMapper mapper, Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new BizException("JSON_SERIALIZE_FAILED", "快照序列化失败");
        }
    }

    public static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new BizException("SHA256_UNAVAILABLE", "SHA-256 不可用");
        }
    }
}
