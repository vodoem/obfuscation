package ru.rsreu;


import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.Base64;

public class Obfuscator {
    private final boolean doRename;
    private final boolean doStrings;
    private final boolean doDeadCode;
    private final boolean doNumbers;
    private final Random rnd = new Random();

    private static final Set<String> JAVA_KEYWORDS = new HashSet<>(Arrays.asList(
            "abstract","assert","boolean","break","byte","case","catch","char","class","const","continue",
            "default","do","double","else","enum","extends","final","finally","float","for","goto","if",
            "implements","import","instanceof","int","interface","long","native","new","package","private",
            "protected","public","return","short","static","strictfp","super","switch","synchronized","this",
            "throw","throws","transient","try","void","volatile","while","true","false","null"
    ));

    private static final Set<String> SYSTEM_CLASSES = Set.of(
            "JFrame","JPanel","JButton","JLabel","JTextArea","JTextField","JScrollPane","JTabbedPane","JComponent",
            "JOptionPane","WindowConstants","GridBagLayout","GridBagConstraints","BorderFactory","Insets",
            "FlowLayout","BorderLayout","EmptyBorder","Component",
            "BigInteger","SecureRandom","StringTokenizer","StringBuilder","List","ArrayList","Objects",
            "Document","PlainDocument"
    );

    private static final Set<String> SYSTEM_METHODS = Set.of(
            "setBorder","setEditable","setSize","setLocationRelativeTo","setDefaultCloseOperation","setDocument",
            "setFont","setLineWrap","setWrapStyleWord","setText","setVisible","getContentPane","addActionListener",
            "addTab","append","multiply","subtract","add","compareTo","equals","modInverse","modPow","gcd",
            "intValueExact","signum","bitLength","valueOf","isProbablePrime","toString","requireNonNull",
            "hasMoreTokens","nextToken","length","charAt","trim","isEmpty","size","get","showMessageDialog","min"
    );


    private static final Set<String> COMMON_TYPES = new HashSet<>(Arrays.asList(
            "String","Integer","Long","Double","Float","BigInteger","List","Map","Set","ArrayList","Objects","Arrays","Optional",
            "IOException","RuntimeException","Exception","System","Math","SecureRandom","Document","PlainDocument"
    ));

    public Obfuscator(boolean doRename, boolean doStrings, boolean doDeadCode, boolean doNumbers) {
        this.doRename = doRename;
        this.doStrings = doStrings;
        this.doDeadCode = doDeadCode;
        this.doNumbers = doNumbers;
    }

    public String obfuscate(String src) {
        List<Segment> segments = splitToSegments(src);

        Map<String, String> renameMap = new HashMap<>();
        if (doRename) {
            Set<String> ids = collectIdentifiers(segments);
            NameGenerator gen = new NameGenerator();
            for (String id : ids) {
                if ("main".equals(id) || "args".equals(id)) continue;
                renameMap.put(id, gen.genName());
            }
        }

        StringBuilder out = new StringBuilder();
        for (Segment s : segments) {
            if (s.type == Segment.SegmentType.CODE) {
                String code = s.text;
                if (doRename && !renameMap.isEmpty()) {
                    code = replaceIdentifiers(code, renameMap);
                }
                if (doNumbers) {
                    code = transformNumbers(code);
                }
                out.append(code);
            } else if (s.type == Segment.SegmentType.STRING) {
                if (doStrings) {
                    String literal = s.text;
                    String inner = literal.substring(1, literal.length()-1);
                    int key = rnd.nextInt(254) + 1;
                    byte[] enc = xorBytes(inner.getBytes(java.nio.charset.StandardCharsets.UTF_8), (byte) key);
                    String b64 = Base64.getEncoder().encodeToString(enc);
                    String replacement = "__dec(\"" + b64 + "\"," + key + ")";
                    out.append(replacement);
                } else {
                    out.append(s.text);
                }
            } else {
                out.append(s.text);
            }
        }

        String result = out.toString();
        StringBuilder finalOut = new StringBuilder(result);

        if (doStrings) {
            finalOut = insertBeforeLastBrace(finalOut, makeDecoderMethod());
        }
        if (doDeadCode) {
            finalOut = insertBeforeLastBrace(finalOut, makeDeadCodeMany(3));
        }

        return finalOut.toString();
    }

    private List<Segment> splitToSegments(String src) {
        List<Segment> segs = new ArrayList<>();
        int i = 0;
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (c == '/' && i + 1 < n && src.charAt(i + 1) == '/') {
                int start = i;
                i += 2;
                while (i < n && src.charAt(i) != '\n') i++;
                segs.add(new Segment(Segment.SegmentType.COMMENT, src.substring(start, i)));
            } else if (c == '/' && i + 1 < n && src.charAt(i + 1) == '*') {
                int start = i;
                i += 2;
                while (i + 1 < n && !(src.charAt(i) == '*' && src.charAt(i + 1) == '/')) i++;
                if (i + 1 < n) i += 2;
                segs.add(new Segment(Segment.SegmentType.COMMENT, src.substring(start, i)));
            } else if (c == '"') {
                int start = i;
                i++;
                boolean escaped = false;
                while (i < n) {
                    char cc = src.charAt(i);
                    if (cc == '\\' && !escaped) { escaped = true; i++; continue; }
                    if (cc == '"' && !escaped) { i++; break; }
                    escaped = false; i++;
                }
                segs.add(new Segment(Segment.SegmentType.STRING, src.substring(start, i)));
            } else if (c == '\'') {
                int start = i; i++; boolean escaped = false; while (i < n) { char cc = src.charAt(i); if (cc == '\\' && !escaped) { escaped = true; i++; continue; } if (cc == '\'' && !escaped) { i++; break; } escaped = false; i++; } segs.add(new Segment(Segment.SegmentType.CHAR, src.substring(start, i))); }
            else {
                int start = i;
                while (i < n) {
                    char cc = src.charAt(i);
                    if (cc == '/' || cc == '"' || cc == '\'') break;
                    i++;
                }
                segs.add(new Segment(Segment.SegmentType.CODE, src.substring(start, i)));
            }
        }
        return segs;
    }

    private Set<String> collectIdentifiers(List<Segment> segments) {
        Set<String> ids = new HashSet<>();
        Pattern word = Pattern.compile("\\b([A-Za-z_][A-Za-z0-9_]*)\\b");
        for (Segment s : segments) {
            if (s.type != Segment.SegmentType.CODE) continue;
            Matcher m = word.matcher(s.text);
            while (m.find()) {
                String w = m.group(1);
                if (JAVA_KEYWORDS.contains(w)) continue;
                if (SYSTEM_CLASSES.contains(w) || SYSTEM_METHODS.contains(w)) continue;
                if (COMMON_TYPES.contains(w)) continue;
                if (Character.isUpperCase(w.charAt(0)) && w.length() > 1) continue;
                ids.add(w);
            }
        }
        ids.remove("serialVersionUID");
        return ids;
    }

    private String replaceIdentifiers(String code, Map<String, String> map) {
        if (map.isEmpty()) return code;
        List<String> keys = new ArrayList<>(map.keySet());
        keys.sort(Comparator.comparingInt(String::length).reversed());
        String alt = keys.stream().map(Pattern::quote).collect(Collectors.joining("|"));
        Pattern p = Pattern.compile("(?<!\\.)\\b(" + alt + ")\\b");
        Matcher m = p.matcher(code);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String found = m.group(1);
            String repl = map.get(found);
            if (repl == null) repl = found;
            m.appendReplacement(sb, Matcher.quoteReplacement(repl));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private String transformNumbers(String code) {
        Pattern num = Pattern.compile("\\b(\\d+)\\b");
        Matcher m = num.matcher(code);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String s = m.group(1);
            try {
                long value = Long.parseLong(s);
                if (value < 0 || value > Integer.MAX_VALUE) { m.appendReplacement(sb, s); continue; }
                if (value == 0 || value == 1) { m.appendReplacement(sb, s); continue; }
                long a = -1, b = -1;
                for (long k = 2; k * k <= value; k++) {
                    if (value % k == 0) { a = k; b = value / k; break; }
                }
                String repl;
                if (a != -1) {
                    repl = "(" + a + "*" + b + ")";
                } else {
                    int add = (int) (rnd.nextInt((int) Math.min(1000, value - 2)) + 2);
                    int other = (int) (value - add);
                    repl = "(" + add + "+" + other + ")";
                }
                m.appendReplacement(sb, Matcher.quoteReplacement(repl));
            } catch (Exception ex) {
                m.appendReplacement(sb, s);
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private String makeDecoderMethod() {
        return "\n\n    // Метод-декодер, вставленный автоматически обфускатором\n" +
                "    private static String __dec(String b64, int k) {\n" +
                "        try {\n" +
                "            byte[] arr = java.util.Base64.getDecoder().decode(b64);\n" +
                "            for (int i = 0; i < arr.length; i++) arr[i] = (byte)(arr[i] ^ (byte)k);\n" +
                "            return new String(arr, java.nio.charset.StandardCharsets.UTF_8);\n" +
                "        } catch (Exception e) { return \"\"; }\n" +
                "    }\n";
    }

    private String makeDeadCodeMany(int n) {
        StringBuilder sb = new StringBuilder("\n\n    // Вставлен мусорный (dead) код для усложнения анализа\n");
        for (int i = 0; i < n; i++) sb.append(makeOneDead(i));
        return sb.toString();
    }

    private String makeOneDead(int idx) {
        String name = "_dead_" + Math.abs(rnd.nextInt(9000) + 1000);
        int x = rnd.nextInt(100);
        return "    private static void " + name + "() {\n" +
                "        int _x = " + x + ";\n" +
                "        if (_x == -1) {\n" +
                "            System.out.println(\"never: \" + _x);\n" +
                "        }\n" +
                "        for (int i = 0; i < 2; i++) {\n" +
                "            int t = i * _x;\n" +
                "            t = t - t;\n" +
                "        }\n" +
                "    }\n\n";
    }

    private StringBuilder insertBeforeLastBrace(StringBuilder src, String toInsert) {
        int idx = src.lastIndexOf("}");
        if (idx >= 0) src.insert(idx, toInsert);
        else src.append("\n").append(toInsert);
        return src;
    }

    private static byte[] xorBytes(byte[] input, byte key) {
        byte[] out = new byte[input.length];
        for (int i = 0; i < input.length; i++) out[i] = (byte) (input[i] ^ key);
        return out;
    }
}
