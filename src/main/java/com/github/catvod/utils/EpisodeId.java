package com.github.catvod.utils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 播放参数装箱/拆箱工具。
 *
 * <p>逐字段 Base64URL（无填充）编码后用 '.' 连接，替代原来的 "字段1++字段2++字段3" 拼接：
 * <ul>
 *   <li>base64url 字符集只有 [A-Za-z0-9_-]，不含 '+'、'$'、'#'，网盘下发的 token 里即使出现
 *       "++"、"$"、"#" 也不会破坏解析；</li>
 *   <li>任意字段为空串时也能原样还原（'.' 分隔 + limit=-1，不会丢尾部空字段）；</li>
 *   <li>兼容老数据：入参仍包含 "++" 时按老规则拆分（limit=-1，同时修复原来 split 丢空字段导致的数组越界）。</li>
 * </ul>
 */
public final class EpisodeId {

    private static final String SEPARATOR = ".";

    private EpisodeId() {
    }

    /**
     * 装箱：EpisodeId.pack(fileId, shareFileToken, shareId, shareToken)
     */
    public static String pack(String... parts) {
        if (parts == null || parts.length == 0) return "";
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) builder.append(SEPARATOR);
            String part = parts[i];
            if (part == null || part.isEmpty()) continue;
            builder.append(Base64.getUrlEncoder().withoutPadding().encodeToString(part.getBytes(StandardCharsets.UTF_8)));
        }
        return builder.toString();
    }

    /**
     * 拆箱，老格式（含 "++"）自动回退到老规则
     */
    public static String[] unpack(String id) {
        if (id == null || id.isEmpty()) return new String[0];
        if (id.contains("++")) return id.split("\\+\\+", -1);
        String[] parts = id.split("\\.", -1);
        String[] result = new String[parts.length];
        for (int i = 0; i < parts.length; i++) result[i] = decode(parts[i]);
        return result;
    }

    /**
     * 播放列表的 "名称$地址#名称$地址" 分隔符不能出现在名称里
     */
    public static String displayName(String name) {
        return name == null ? "" : name.replace('$', '＄').replace('#', '＃');
    }

    private static String decode(String part) {
        if (part == null || part.isEmpty()) return "";
        try {
            return new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return part;
        }
    }
}
