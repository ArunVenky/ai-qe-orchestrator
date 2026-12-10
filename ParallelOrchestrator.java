import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public class ParallelOrchestrator {

    public static void main(String[] args) {

        long start = System.currentTimeMillis();

        CompletableFuture<String> api =
            CompletableFuture.supplyAsync(() ->
                executeAgent("Generate API test cases for checkout."));

        CompletableFuture<String> ui =
            CompletableFuture.supplyAsync(() ->
                executeAgent("Generate UI test cases for login."));

        CompletableFuture.allOf(api, ui).join();

        System.out.println("API Results:");
        System.out.println(api.join());

        System.out.println("UI Results:");
        System.out.println(ui.join());

        System.out.println("Total execution time: " +
            (System.currentTimeMillis() - start) / 1000.0
            + " seconds");
    }

    static String executeAgent(String prompt) {
        try {
            return AgentRunner.runAgent("qa-agent", prompt);
        } catch (Exception e) {
            throw new CompletionException(e);
        }
    }
}