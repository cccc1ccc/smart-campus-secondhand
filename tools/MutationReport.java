import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Converts PIT XML into reproducible CSV, JSON and Markdown reports. */
public final class MutationReport {
    private static final Set<String> SCORED = Set.of("KILLED", "SURVIVED", "TIMED_OUT");
    private static final Set<String> DETECTED = Set.of("KILLED", "TIMED_OUT");
    private static final Set<String> INVALID = Set.of("NON_VIABLE", "RUN_ERROR", "MEMORY_ERROR");
    private static final String CSV_HEADER =
            "id,file,class,method,line,mutator,status,detected,killingTest,testsRun,description";

    private MutationReport() {
    }

    record Config(Path pitXml, Path output, int minMutants, int minClasses, int minMutators) {
    }

    record Mutant(String id, String file, String className, String method, int line,
                  String mutator, String status, boolean detected, String killingTest,
                  int testsRun, String description) {
        String csv() {
            return String.join(",", csvCell(id), csvCell(file), csvCell(className), csvCell(method),
                    Integer.toString(line), csvCell(mutator), csvCell(status), Boolean.toString(detected),
                    csvCell(killingTest), Integer.toString(testsRun), csvCell(description));
        }

        String json() {
            return "{" +
                    "\"id\":\"" + jsonString(id) + "\"," +
                    "\"file\":\"" + jsonString(file) + "\"," +
                    "\"class\":\"" + jsonString(className) + "\"," +
                    "\"method\":\"" + jsonString(method) + "\"," +
                    "\"line\":" + line + "," +
                    "\"mutator\":\"" + jsonString(mutator) + "\"," +
                    "\"status\":\"" + jsonString(status) + "\"," +
                    "\"detected\":" + detected + "," +
                    "\"killingTest\":\"" + jsonString(killingTest) + "\"," +
                    "\"testsRun\":" + testsRun + "," +
                    "\"description\":\"" + jsonString(description) + "\"}";
        }
    }

    public static void main(String[] args) throws Exception {
        Config config = parseArgs(args);
        List<Mutant> mutants = readPitXml(config.pitXml());
        Files.createDirectories(config.output());

        writeMutants(config.output().resolve("mutations.csv"), mutants);
        writeJson(config.output().resolve("mutations.json"), mutants);
        writeMutants(config.output().resolve("survivors.csv"), filter(mutants, "SURVIVED"));
        writeMutants(config.output().resolve("no-coverage.csv"), filter(mutants, "NO_COVERAGE"));
        writeInvalid(config.output().resolve("invalid-mutants.csv"),
                mutants.stream().filter(m -> INVALID.contains(m.status())).toList());
        Files.writeString(config.output().resolve("compile-failures.csv"),
                "id,class,method,line,mutator,description\n", StandardCharsets.UTF_8);

        List<String> problems = qualityProblems(config, mutants);
        String markdown = markdown(config, mutants, problems);
        Files.writeString(config.output().resolve("report.md"), markdown, StandardCharsets.UTF_8);

        long detected = mutants.stream().filter(m -> DETECTED.contains(m.status())).count();
        long survived = mutants.stream().filter(m -> m.status().equals("SURVIVED")).count();
        long denominator = detected + survived;
        double score = denominator == 0 ? 0 : detected * 100.0 / denominator;
        System.out.printf(Locale.ROOT,
                "Mutants: %d, detected: %d, survived: %d, mutation score: %.2f%%%n",
                mutants.size(), detected, survived, score);
        System.out.println("Reports: " + config.output().toAbsolutePath());
        if (!problems.isEmpty()) {
            throw new IllegalStateException(String.join("; ", problems));
        }
    }

    private static Config parseArgs(String[] args) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            if (!args[i].startsWith("--") || i + 1 >= args.length) {
                throw new IllegalArgumentException("Arguments must be --name value pairs");
            }
            values.put(args[i], args[i + 1]);
        }
        if (!values.containsKey("--pit") || !values.containsKey("--out")) {
            throw new IllegalArgumentException(
                    "Usage: java tools/MutationReport.java --pit <mutations.xml> --out <directory> " +
                            "[--min-mutants 50] [--min-classes 3] [--min-mutators 4]");
        }
        return new Config(Path.of(values.get("--pit")), Path.of(values.get("--out")),
                intValue(values, "--min-mutants", 50), intValue(values, "--min-classes", 3),
                intValue(values, "--min-mutators", 4));
    }

    private static int intValue(Map<String, String> values, String key, int fallback) {
        return values.containsKey(key) ? Integer.parseInt(values.get(key)) : fallback;
    }

    private static List<Mutant> readPitXml(Path input) throws Exception {
        if (!Files.isRegularFile(input)) {
            throw new IOException("PIT XML not found: " + input.toAbsolutePath());
        }
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        Document document;
        try {
            document = factory.newDocumentBuilder().parse(input.toFile());
        } catch (SAXException ex) {
            throw new IOException("Cannot parse PIT XML: " + input, ex);
        }
        NodeList nodes = document.getElementsByTagName("mutation");
        List<Mutant> mutants = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Element node = (Element) nodes.item(i);
            mutants.add(new Mutant(String.format(Locale.ROOT, "M%03d", i + 1),
                    child(node, "sourceFile"), child(node, "mutatedClass"),
                    child(node, "mutatedMethod"), intChild(node, "lineNumber"),
                    simpleMutator(child(node, "mutator")), node.getAttribute("status"),
                    Boolean.parseBoolean(node.getAttribute("detected")), child(node, "killingTest"),
                    intAttribute(node, "numberOfTestsRun"), child(node, "description")));
        }
        return mutants;
    }

    private static String child(Element parent, String name) {
        NodeList nodes = parent.getElementsByTagName(name);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().trim();
    }

    private static int intChild(Element parent, String name) {
        String value = child(parent, name);
        return value.isEmpty() ? 0 : Integer.parseInt(value);
    }

    private static int intAttribute(Element node, String name) {
        String value = node.getAttribute(name);
        return value.isEmpty() ? 0 : Integer.parseInt(value);
    }

    private static String simpleMutator(String value) {
        int lastDot = value.lastIndexOf('.');
        return lastDot < 0 ? value : value.substring(lastDot + 1);
    }

    private static List<Mutant> filter(List<Mutant> mutants, String status) {
        return mutants.stream().filter(m -> m.status().equals(status)).toList();
    }

    private static void writeMutants(Path output, List<Mutant> mutants) throws IOException {
        String body = mutants.stream().map(Mutant::csv).collect(Collectors.joining("\n"));
        Files.writeString(output, CSV_HEADER + "\n" + body + (body.isEmpty() ? "" : "\n"),
                StandardCharsets.UTF_8);
    }

    private static void writeInvalid(Path output, List<Mutant> mutants) throws IOException {
        String body = mutants.stream()
                .map(m -> String.join(",", csvCell(m.id()), csvCell(m.className()), csvCell(m.method()),
                        Integer.toString(m.line()), csvCell(m.mutator()), csvCell(m.status()),
                        csvCell(m.description())))
                .collect(Collectors.joining("\n"));
        Files.writeString(output, "id,class,method,line,mutator,status,description\n" + body
                + (body.isEmpty() ? "" : "\n"), StandardCharsets.UTF_8);
    }

    private static void writeJson(Path output, List<Mutant> mutants) throws IOException {
        String body = mutants.stream().map(Mutant::json).collect(Collectors.joining(",\n  "));
        Files.writeString(output, "[\n  " + body + "\n]\n", StandardCharsets.UTF_8);
    }

    private static List<String> qualityProblems(Config config, List<Mutant> mutants) {
        List<Mutant> executed = mutants.stream().filter(m -> SCORED.contains(m.status())).toList();
        long classes = executed.stream().map(Mutant::className).distinct().count();
        long operators = executed.stream().map(Mutant::mutator).distinct().count();
        List<String> problems = new ArrayList<>();
        if (executed.size() < config.minMutants()) {
            problems.add("Only " + executed.size() + " executed mutants; need " + config.minMutants());
        }
        if (classes < config.minClasses()) {
            problems.add("Only " + classes + " mutated classes; need " + config.minClasses());
        }
        if (operators < config.minMutators()) {
            problems.add("Only " + operators + " mutation operators; need " + config.minMutators());
        }
        return problems;
    }

    private static String markdown(Config config, List<Mutant> mutants, List<String> problems) {
        StringBuilder out = new StringBuilder();
        out.append("# Mutation Testing Report\n\n");
        out.append("Generated at: ").append(Instant.now()).append("\n\n");
        out.append("Source: `").append(config.pitXml().toAbsolutePath()).append("`\n\n");
        long detected = mutants.stream().filter(m -> DETECTED.contains(m.status())).count();
        long survived = mutants.stream().filter(m -> m.status().equals("SURVIVED")).count();
        long noCoverage = mutants.stream().filter(m -> m.status().equals("NO_COVERAGE")).count();
        long invalid = mutants.stream().filter(m -> INVALID.contains(m.status())).count();
        long denominator = detected + survived;
        double score = denominator == 0 ? 0 : detected * 100.0 / denominator;

        out.append("## Summary\n\n");
        out.append("Mutation Score = (KILLED + TIMED_OUT) / (KILLED + TIMED_OUT + SURVIVED).\n\n");
        out.append("NO_COVERAGE and invalid mutants are excluded from the score.\n\n");
        out.append("| Metric | Value |\n|---|---:|\n");
        out.append("| Total mutants | ").append(mutants.size()).append(" |\n");
        out.append("| Detected (killed + timed out) | ").append(detected).append(" |\n");
        out.append("| Survived | ").append(survived).append(" |\n");
        out.append("| No coverage | ").append(noCoverage).append(" |\n");
        out.append("| Invalid / run error | ").append(invalid).append(" |\n");
        out.append(String.format(Locale.ROOT, "| Mutation Score | %.2f%% |%n", score));
        out.append("| Quality gate | ").append(problems.isEmpty() ? "PASS" : "FAIL").append(" |\n\n");
        if (!problems.isEmpty()) {
            out.append("Quality issues:\n\n");
            problems.forEach(problem -> out.append("- ").append(problem).append("\n"));
            out.append("\n");
        }

        appendBreakdown(out, "By class", group(mutants, true));
        appendBreakdown(out, "By mutation operator", group(mutants, false));

        out.append("## Surviving mutants\n\n");
        List<Mutant> survivors = filter(mutants, "SURVIVED");
        if (survivors.isEmpty()) {
            out.append("None.\n\n");
        } else {
            out.append("| ID | Class | Method | Line | Operator | Description |\n");
            out.append("|---|---|---|---:|---|---|\n");
            survivors.forEach(m -> out.append("| ").append(m.id()).append(" | ")
                    .append(md(m.className())).append(" | ").append(md(m.method())).append(" | ")
                    .append(m.line()).append(" | ").append(md(m.mutator())).append(" | ")
                    .append(md(m.description())).append(" |\n"));
            out.append("\n");
        }

        out.append("## Interpretation notes\n\n");
        out.append("- PIT mutates bytecode, so source-level javac failures are not applicable; ")
                .append("`compile-failures.csv` is intentionally empty.\n");
        out.append("- NON_VIABLE, RUN_ERROR and MEMORY_ERROR entries are listed in ")
                .append("`invalid-mutants.csv`, never counted as killed.\n");
        out.append("- Survived does not automatically mean equivalent. Review the branch and add a ")
                .append("regression test only when the mutant changes observable behavior.\n");
        out.append("- PIT descriptions explain the bytecode mutation. Source snippets should be read at ")
                .append("the reported file and line before writing the final course report.\n");
        return out.toString();
    }

    private static Map<String, List<Mutant>> group(List<Mutant> mutants, boolean byClass) {
        return mutants.stream().collect(Collectors.groupingBy(
                m -> byClass ? m.className() : m.mutator(), TreeMap::new, Collectors.toList()));
    }

    private static void appendBreakdown(StringBuilder out, String title, Map<String, List<Mutant>> groups) {
        out.append("## ").append(title).append("\n\n");
        out.append("| Name | Total | Detected | Survived | No coverage | Score |\n");
        out.append("|---|---:|---:|---:|---:|---:|\n");
        groups.forEach((name, list) -> {
            long detected = list.stream().filter(m -> DETECTED.contains(m.status())).count();
            long survived = list.stream().filter(m -> m.status().equals("SURVIVED")).count();
            long noCoverage = list.stream().filter(m -> m.status().equals("NO_COVERAGE")).count();
            long denominator = detected + survived;
            double score = denominator == 0 ? 0 : detected * 100.0 / denominator;
            out.append("| ").append(md(name)).append(" | ").append(list.size()).append(" | ")
                    .append(detected).append(" | ").append(survived).append(" | ").append(noCoverage)
                    .append(String.format(Locale.ROOT, " | %.2f%% |%n", score));
        });
        out.append("\n");
    }

    private static String csvCell(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static String jsonString(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }

    private static String md(String value) {
        return value.replace("|", "\\|").replace("\n", " ").replace("\r", " ");
    }
}
