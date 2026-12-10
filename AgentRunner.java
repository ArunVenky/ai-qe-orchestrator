import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
public class AgentRunner {

    public static String runAgent(
            String agentName, String prompt)
            throws Exception {

       boolean isWindows = System.getProperty("os.name")
        .startsWith("Windows");

List<String> command = new ArrayList<>();

if (isWindows) {
    command.add("cmd.exe");
    command.add("/c");
}

command.addAll(List.of(
    "copilot",
    "--agent", agentName,
    "--prompt", prompt,
    "--silent",
    "--allow-tool=read",
    "--allow-tool=search",
    "--deny-tool=write",
    "--deny-tool=shell"
));

ProcessBuilder pb = new ProcessBuilder(command);

        pb.redirectError(ProcessBuilder.Redirect.INHERIT);

        Process process = pb.start();

        String output = new String(
            process.getInputStream().readAllBytes(),
            StandardCharsets.UTF_8
        );

        int exitCode = process.waitFor();

        if (exitCode != 0) {
            throw new RuntimeException(
                "Agent execution failed: " + agentName
            );
        }

        return output;
    }

    public static void main(String[] args)
            throws Exception {

        String output = runAgent(
            "qa-agent",
            "Generate test cases for the login feature."
        );

        System.out.println(output);
    }
}