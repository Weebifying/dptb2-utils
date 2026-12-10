package weebify.dptb2utils.utils;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// courtesy to claude.. lol
public class ChatLinks {
    private ChatLinks() {}

    public static MutableComponent linkify(String text) {
        MutableComponent out = Component.empty();
        if (text == null || text.isEmpty()) return out;

        int last = 0;
        for (Span span : findLinks(text)) {
            if (span.start > last) {
                out.append(Component.literal(text.substring(last, span.start)));
            }
            out.append(link(span.url));
            last = span.end;
        }
        if (last < text.length()) {
            out.append(Component.literal(text.substring(last)));
        }
        return out;
    }

    private static MutableComponent link(String url) {
        URI uri = URI.create(url); // already validated in findLinks
        return Component.literal(url).withStyle(style -> style
                .withClickEvent(new ClickEvent.OpenUrl(uri))
                .withHoverEvent(new HoverEvent.ShowText(
                        Component.literal("Open link:\n").append(Component.literal(url).withStyle(ChatFormatting.AQUA))))
                .withColor(ChatFormatting.AQUA)
                .withUnderlined(true));
    }

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);
    private static final String TRAILING = ".,!?:;)]}'\"";

    static final class Span {
        final int start, end;
        final String url;

        Span(int start, int end, String url) {
            this.start = start;
            this.end = end;
            this.url = url;
        }
    }

    static List<Span> findLinks(String text) {
        List<Span> spans = new ArrayList<>();
        Matcher m = URL.matcher(text);
        while (m.find()) {
            int start = m.start();
            int end = m.end();

            while (end > start) {
                char c = text.charAt(end - 1);
                if (TRAILING.indexOf(c) < 0) break;
                if (c == ')' && count(text, start, end, '(') >= count(text, start, end, ')')) break;
                if (c == ']' && count(text, start, end, '[') >= count(text, start, end, ']')) break;
                end--;
            }

            String url = text.substring(start, end);
            if (!isAllowed(url)) continue;

            int spanStart = start;
            int spanEnd = end;
            if (start > 0 && text.charAt(start - 1) == '<' && end < text.length() && text.charAt(end) == '>') {
                spanStart--;
                spanEnd++;
            }

            spans.add(new Span(spanStart, spanEnd, url));
        }
        return spans;
    }

    private static boolean isAllowed(String url) {
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            return scheme != null
                    && (scheme.toLowerCase(Locale.ROOT).equals("http") || scheme.toLowerCase(Locale.ROOT).equals("https"))
                    && host != null && !host.isEmpty();
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private static int count(String s, int from, int to, char c) {
        int n = 0;
        for (int i = from; i < to; i++) {
            if (s.charAt(i) == c) n++;
        }
        return n;
    }
}
