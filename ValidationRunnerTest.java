import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;

public class ValidationRunnerTest {
    private static final String VALID = """
        [
          {"id":"min","scenario":"min","quantity":1,"expectedStatus":201,"priority":"HIGH"},
          {"id":"middle","scenario":"middle","quantity":2,"expectedStatus":201,"priority":"HIGH"},
          {"id":"max","scenario":"max","quantity":100,"expectedStatus":201,"priority":"HIGH"},
          {"id":"below","scenario":"below","quantity":0,"expectedStatus":400,"priority":"HIGH"},
          {"id":"above","scenario":"above","quantity":101,"expectedStatus":400,"priority":"HIGH"},
          {"id":"decimal","scenario":"decimal","quantity":2.5,"expectedStatus":400,"priority":"HIGH"},
          {"id":"string","scenario":"string","quantity":"5","expectedStatus":400,"priority":"HIGH"},
          {"id":"null","scenario":"null","quantity":null,"expectedStatus":400,"priority":"HIGH"},
          {"id":"boolean","scenario":"boolean","quantity":true,"expectedStatus":400,"priority":"HIGH"},
          {"id":"array","scenario":"array","quantity":[5],"expectedStatus":400,"priority":"HIGH"},
          {"id":"object","scenario":"object","quantity":{},"expectedStatus":400,"priority":"HIGH"}
        ]
        """;

    public static void main(String[] args) throws Exception {
        Path root = Path.of(".").toAbsolutePath().normalize();
        Path fixture = Files.createTempDirectory(root, ".validation-test-");
        try {
            Files.copy(root.resolve("validate.cjs"), fixture.resolve("validate.cjs"));
            Files.copy(root.resolve("schema.json"), fixture.resolve("schema.json"));
            testAlreadyValid(fixture);
            testRevision(fixture);
            testSecondRetrySucceeds(fixture);
            testRetryLimit(fixture);
            testPassingCasesProtected(fixture);
            testMissingBoundaries(fixture);
            testSchemaFailure(fixture);
            testConcurrentChange(fixture);
            System.out.println("ValidationRunner tests passed.");
        } finally {
            Files.deleteIfExists(fixture.resolve("testcases.json"));
            Files.deleteIfExists(fixture.resolve("schema.json"));
            Files.deleteIfExists(fixture.resolve("validate.cjs"));
            Files.deleteIfExists(fixture);
        }
    }

    private static void testAlreadyValid(Path root) throws Exception {
        write(root, VALID);
        int[] calls = {0};
        check(new ValidationRunner(root, prompt -> {
            calls[0]++;
            return "";
        }).run(), "valid input should pass");
        check(calls[0] == 0, "valid input must not call the agent");
        check(Files.readString(root.resolve("testcases.json")).equals(VALID), "valid input changed");
    }

    private static void testRevision(Path root) throws Exception {
        JsonArray cases = parse(VALID);
        cases.get(1).getAsJsonObject().addProperty("expectedStatus", 400);
        write(root, cases.toString());
        int[] calls = {0};
        check(new ValidationRunner(root, prompt -> {
            calls[0]++;
            JsonArray revised = candidate(root, prompt);
            revised.get(1).getAsJsonObject().addProperty("expectedStatus", 201);
            return revised.toString();
        }).run(), "corrected test should pass");
        check(calls[0] == 1, "expected one revision");
        check(parse(Files.readString(root.resolve("testcases.json"))).get(1)
            .getAsJsonObject().get("expectedStatus").getAsInt() == 201, "revision was not saved");
    }

    private static void testRetryLimit(Path root) throws Exception {
        JsonArray cases = parse(VALID);
        cases.get(1).getAsJsonObject().addProperty("expectedStatus", 400);
        String original = cases.toString();
        write(root, original);
        int[] calls = {0};
        check(!new ValidationRunner(root, prompt -> {
            calls[0]++;
            return "not JSON";
        }).run(), "invalid revisions should fail");
        check(calls[0] == 2, "expected exactly two attempts");
        check(Files.readString(root.resolve("testcases.json")).equals(original), "failure changed original");
    }

    private static void testSecondRetrySucceeds(Path root) throws Exception {
        JsonArray cases = parse(VALID);
        cases.get(1).getAsJsonObject().addProperty("expectedStatus", 400);
        write(root, cases.toString());
        int[] calls = {0};
        check(new ValidationRunner(root, prompt -> {
            calls[0]++;
            if (calls[0] == 1) {
                return "not JSON";
            }
            JsonArray revised = candidate(root, prompt);
            revised.get(1).getAsJsonObject().addProperty("expectedStatus", 201);
            return revised.toString();
        }).run(), "second revision should be allowed to pass");
        check(calls[0] == 2, "expected two revision attempts");
    }

    private static void testPassingCasesProtected(Path root) throws Exception {
        JsonArray cases = parse(VALID);
        cases.get(1).getAsJsonObject().addProperty("expectedStatus", 400);
        String original = cases.toString();
        write(root, original);
        check(!new ValidationRunner(root, prompt -> {
            JsonArray revised = candidate(root, prompt);
            revised.get(1).getAsJsonObject().addProperty("expectedStatus", 201);
            revised.get(0).getAsJsonObject().addProperty("scenario", "changed");
            return revised.toString();
        }).run(), "changes to passing tests must fail");
        check(Files.readString(root.resolve("testcases.json")).equals(original), "protected case changed");
    }

    private static void testMissingBoundaries(Path root) throws Exception {
        JsonArray cases = parse(VALID);
        cases.remove(4);
        cases.remove(2);
        write(root, cases.toString());
        check(new ValidationRunner(root, prompt -> {
            JsonArray revised = candidate(root, prompt);
            revised.add(parse(VALID).get(2));
            revised.add(parse(VALID).get(4));
            return revised.toString();
        }).run(), "missing 100 and 101 boundaries should be added");
    }

    private static void testSchemaFailure(Path root) throws Exception {
        JsonArray cases = parse(VALID);
        cases.get(1).getAsJsonObject().remove("priority");
        write(root, cases.toString());
        check(new ValidationRunner(root, prompt -> {
            JsonArray revised = candidate(root, prompt);
            revised.get(1).getAsJsonObject().addProperty("priority", "HIGH");
            return revised.toString();
        }).run(), "schema failure should identify the affected case");
    }

    private static void testConcurrentChange(Path root) throws Exception {
        JsonArray cases = parse(VALID);
        cases.get(1).getAsJsonObject().addProperty("expectedStatus", 400);
        write(root, cases.toString());
        String external = "changed externally";
        try {
            new ValidationRunner(root, prompt -> {
                JsonArray revised = candidate(root, prompt);
                revised.get(1).getAsJsonObject().addProperty("expectedStatus", 201);
                write(root, external);
                return revised.toString();
            }).run();
            throw new AssertionError("concurrent change should stop replacement");
        } catch (java.io.IOException expected) {
            check(Files.readString(root.resolve("testcases.json")).equals(external),
                "concurrent change was overwritten");
        }
    }

    private static JsonArray candidate(Path root, String prompt) throws Exception {
        String folder = prompt.substring("Read ".length(), prompt.indexOf("\\testcases.json"));
        return parse(Files.readString(root.resolve(folder).resolve("testcases.json")));
    }

    private static JsonArray parse(String text) {
        return JsonParser.parseString(text).getAsJsonArray();
    }

    private static void write(Path root, String text) throws Exception {
        Files.writeString(root.resolve("testcases.json"), text);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
