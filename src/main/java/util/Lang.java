package util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The two languages of the interface. The English text is the key; /i18n/fr.po gives the French one. A text without a
 * translation is shown in English. Messages are stored in English, so each reader sees them in their own language.
 *
 * <p>Pages use it as a map, {@code ${tr['Save']}}, or with values, {@code ${tr.of('Page {0} of {1}', a, b)}}.
 */
public final class Lang extends AbstractMap<String, String> {
    private static final Pattern VALUE = Pattern.compile("\\{(\\d)}");
    private static final Pattern NUMBERING = Pattern.compile("^(\\s*\\d+\\s*[.)-]\\s*)(.+)$");

    public static final Lang ENGLISH = new Lang(Locale.ENGLISH, Map.of(), Set.of(), Set.of());
    public static final Lang FRENCH = french();
    private static final ThreadLocal<Lang> CURRENT = ThreadLocal.withInitial(() -> ENGLISH);

    private final Locale locale;
    private final Map<String, String> texts;
    private final List<Template> messages;
    private final List<Template> reports;

    /** A message with values, such as {@code {0} is already an expert on {1}}. */
    private record Template(Pattern english, List<Integer> order, String translation, int literals) {
    }

    private Lang(Locale locale, Map<String, String> texts, Set<String> messages, Set<String> reports) {
        this.locale = locale;
        this.texts = texts;
        this.messages = templates(messages);
        this.reports = templates(reports);
    }

    /** The most precise ones first. */
    private List<Template> templates(Set<String> keys) {
        return keys.stream().map(key -> template(key, texts.get(key)))
                .sorted(Comparator.comparingInt(Template::literals).reversed()).toList();
    }

    /** "fr" or "fr-TN" is French; everything else is English. */
    public static Lang named(String code) {
        return code != null && code.toLowerCase(Locale.ROOT).startsWith("fr") ? FRENCH : ENGLISH;
    }

    /** The language of the request being answered. Background jobs write English. */
    public static Lang current() {
        return CURRENT.get();
    }

    public static void use(Lang lang) {
        CURRENT.set(lang);
    }

    public static void reset() {
        CURRENT.remove();
    }

    /** Translates into the language of the current request. */
    public static String t(String english, Object... values) {
        return current().of(english, values);
    }

    public Locale getLocale() {
        return locale;
    }

    public String getCode() {
        return locale.getLanguage();
    }

    public String of(String english, Object... values) {
        return fill(get(english), values);
    }

    /** A date in words, such as "Friday 1 January 2027". */
    public String date(java.time.temporal.TemporalAccessor date, String pattern) {
        return java.time.format.DateTimeFormatter.ofPattern(pattern, locale).format(date);
    }

    /** One text, or several lines that may be numbered, as in the steps of a repair. */
    @Override
    public String get(Object key) {
        if (key == null) {
            return null;
        }
        String english = key.toString();
        String found = texts.get(english);
        if (found != null || texts.isEmpty()) {
            return found == null ? english : found;
        }
        if (english.indexOf('\n') >= 0) {
            return english.lines().map(this::line).collect(Collectors.joining("\n"));
        }
        return line(english);
    }

    private String line(String english) {
        Matcher numbered = NUMBERING.matcher(english);
        return numbered.matches() ? numbered.group(1) + texts.getOrDefault(numbered.group(2), numbered.group(2))
                : texts.getOrDefault(english, english);
    }

    /** Translates a finished message: a stored notification, or the text of a refusal. */
    public String message(String english) {
        if (english == null || texts.isEmpty() || texts.containsKey(english)) {
            return get(english);
        }
        String found = filled(english, messages);
        return found != null ? found : english.indexOf('\n') < 0 ? written(english)
                : english.lines().map(this::message).collect(Collectors.joining("\n"));
    }

    /** Titles and reports are written by people; only the words added by the application are translated. */
    public String written(String text) {
        if (text == null || texts.isEmpty()) {
            return text;
        }
        return text.lines().map(line -> {
            String found = filled(line, reports);
            return found == null ? get(line) : found;
        }).collect(Collectors.joining("\n"));
    }

    private String filled(String english, List<Template> templates) {
        for (Template template : templates) {
            Matcher matcher = template.english.matcher(english);
            if (matcher.matches()) {
                Object[] values = new Object[10];
                for (int i = 0; i < template.order.size(); i++) {
                    values[template.order.get(i)] = written(matcher.group(i + 1));
                }
                return fill(template.translation, values);
            }
        }
        return null;
    }

    /** The same as {@link #message}, as a map for the pages: {@code ${said[n.message]}}. */
    public Map<String, String> messages() {
        return new AbstractMap<>() {
            @Override
            public String get(Object key) {
                return key == null ? null : message(key.toString());
            }

            @Override
            public Set<Entry<String, String>> entrySet() {
                return texts.entrySet();
            }
        };
    }

    public boolean has(String english) {
        return texts.containsKey(english);
    }

    @Override
    public Set<Entry<String, String>> entrySet() {
        return texts.entrySet();
    }

    private static String fill(String text, Object... values) {
        if (values.length == 0) {
            return text;
        }
        return VALUE.matcher(text).replaceAll(m -> {
            int index = Integer.parseInt(m.group(1));
            return Matcher.quoteReplacement(index < values.length ? String.valueOf(values[index]) : m.group());
        });
    }

    private static Template template(String english, String translation) {
        StringBuilder regex = new StringBuilder();
        List<Integer> order = new ArrayList<>();
        Matcher value = VALUE.matcher(english);
        int from = 0;
        int literals = 0;
        while (value.find()) {
            regex.append(Pattern.quote(english.substring(from, value.start()))).append("(.+?)");
            literals += value.start() - from;
            order.add(Integer.valueOf(value.group(1)));
            from = value.end();
        }
        regex.append(Pattern.quote(english.substring(from)));
        return new Template(Pattern.compile(regex.toString(), Pattern.DOTALL), order, translation,
                literals + english.length() - from);
    }

    /**
     * Reads the part of the gettext format used here: one line of msgid, one line of msgstr. "#. message" marks a text
     * that reaches the reader already filled in, so it has to be recognised; "#. report" marks the same around words written by people.
     */
    private static Lang french() {
        String path = "/i18n/fr.po";
        Map<String, String> texts = new HashMap<>();
        Set<String> messages = new HashSet<>();
        Set<String> reports = new HashSet<>();
        try (InputStream input = Lang.class.getResourceAsStream(path);
             BufferedReader lines = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String key = null;
            Set<String> mark = null;
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                if (line.startsWith("msgid \"")) {
                    key = unquote(line.substring(6));
                    if (mark != null) {
                        mark.add(key);
                    }
                    mark = null;
                } else if (line.startsWith("#. ")) {
                    mark = line.endsWith("report") ? reports : messages;
                } else if (line.startsWith("msgstr \"") && key != null && !key.isEmpty()) {
                    String translation = unquote(line.substring(7));
                    if (!translation.isEmpty() && texts.put(key, translation) != null) {
                        throw new IllegalStateException("Translated twice in " + path + ": " + key);
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
        return new Lang(Locale.FRENCH, Map.copyOf(texts), messages, reports);
    }

    private static String unquote(String quoted) {
        return quoted.strip().replaceAll("^\"|\"$", "").replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
