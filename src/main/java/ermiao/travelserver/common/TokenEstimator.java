package ermiao.travelserver.common;

/**
 * 本地 token 粗略估算，用于 chat_message.token_count 落库。
 * <p>
 * 不额外引入分词库：中文字符按 1 token/字，其余字符按 4 字符 ≈ 1 token 估算。
 * 流式接口上游未返回 usage 时作为兜底，误差可接受。
 */
public final class TokenEstimator {

    private TokenEstimator() {
    }

    public static int estimate(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        int tokens = 0;
        int otherChars = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            if (Character.isWhitespace(codePoint)) {
                continue;
            }
            if (isCjk(codePoint)) {
                tokens++;
            } else {
                otherChars++;
            }
        }
        tokens += (otherChars + 3) / 4;
        return Math.max(1, tokens);
    }

    private static boolean isCjk(int codePoint) {
        return (codePoint >= 0x4E00 && codePoint <= 0x9FFF)
                || (codePoint >= 0x3400 && codePoint <= 0x4DBF)
                || (codePoint >= 0x20000 && codePoint <= 0x2A6DF)
                || (codePoint >= 0x3040 && codePoint <= 0x30FF)
                || (codePoint >= 0xAC00 && codePoint <= 0xD7AF);
    }
}
