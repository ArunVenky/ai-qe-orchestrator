import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.*;

public class TaskOrchestrator {

    record Task(
        String taskId,
        String agent,
        String capability,
        String prompt
    ) {}

    public static void main(String[] args)
            throws Exception {

        // 1. Read tasks
        String json = Files.readString(
            Path.of("tasks.json")
        );

        Task[] tasks = new Gson().fromJson(
            json, Task[].class
        );

        // 2. Create two workers
        ExecutorService executor =
            Executors.newFixedThreadPool(2);

        // 3. Submit all tasks
        for (Task task : tasks) {
            executor.submit(() -> executeTask(task));
        }

        // 4. Wait for completion
        executor.shutdown();

        executor.awaitTermination(
            1, TimeUnit.MINUTES
        );

        System.out.println("Orchestrator finished.");
    }

static void executeTask(Task task) {
    try {
        System.out.println(
            "START: " + task.taskId()
        );

        String output = AgentRunner.runAgent(
            task.agent(),
            task.prompt()
        );

        Files.createDirectories(Path.of("results"));

        Files.writeString(
            Path.of("results", task.taskId() + ".md"),
            output
        );

        System.out.println(
            "SUCCESS: " + task.taskId()
        );

    } catch (Exception e) {
        System.err.println(
            "FAILED: " + task.taskId()
            + " | " + e.getMessage()
        );
    }
}
}