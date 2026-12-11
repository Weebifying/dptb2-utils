package weebify.dptb2utils.utils;

import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns http(s) URLs inside plain text into clickable chat links.
 * Only ever creates OPEN_URL click events, so text can't smuggle in commands.
 */
public final class ChatLinks {
    private ChatLinks() {}

    /** Plain text in, component out; every valid http(s) URL becomes an underlined, clickable link. */
    public static IChatComponent linkify(String text) {
        IChatComponent out = new ChatComponentText("");
        if (text == null || text.isEmpty()) return out;

        int last = 0;
        for (Span span : findLinks(text)) {
            if (span.start > last) {
                out.appendSibling(new ChatComponentText(text.substring(last, span.start)));
            }
            out.appendSibling(link(span.url));
            last = span.end;
        }
        if (last < text.length()) {
            out.appendSibling(new ChatComponentText(text.substring(last)));
        }
        return out;
    }

    private static IChatComponent link(String url) {
        IChatComponent hover = new ChatComponentText("Open link:\n");
        IChatComponent hoverUrl = new ChatComponentText(url);
        hoverUrl.getChatStyle().setColor(EnumChatFormatting.AQUA);
        hover.appendSibling(hoverUrl);

        IChatComponent link = new ChatComponentText(url);
        ChatStyle style = link.getChatStyle();
        style.setChatClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url));
        style.setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover));
        style.setColor(EnumChatFormatting.AQUA);
        style.setUnderlined(true);
        return link;
    }

    // --- parsing (no Minecraft classes below; identical in the 26.x copy) ---

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);
    private static final String TRAILING = ".,!?:;)]}'\"";

    /** A link found in the text: [start, end) is the part of the text it replaces. */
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

            // "see https://x.com/a." -> the full stop isn't part of the link,
            // but keep a closing bracket that has a matching opener inside the URL (wiki-style links)
            while (end > start) {
                char c = text.charAt(end - 1);
                if (TRAILING.indexOf(c) < 0) break;
                if (c == ')' && count(text, start, end, '(') >= count(text, start, end, ')')) break;
                if (c == ']' && count(text, start, end, '[') >= count(text, start, end, ']')) break;
                end--;
            }

            String url = text.substring(start, end);
            if (!isAllowed(url)) continue;

            // Discord's embed-suppressing <https://...> form: swallow the brackets too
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
