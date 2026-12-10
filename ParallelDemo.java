import java.util.concurrent.CompletableFuture;

public class ParallelDemo {

    public static void main(String[] args) {

        long start = System.currentTimeMillis();

        CompletableFuture<Void> apiAgent =
                CompletableFuture.runAsync(() ->
                        runAgent("API Agent", 3000));

        CompletableFuture<Void> uiAgent =
                CompletableFuture.runAsync(() ->
                        runAgent("UI Agent", 5000));

        CompletableFuture<Void> dataAgent =
                CompletableFuture.runAsync(() ->
                        runAgent("Data Agent", 2000));

        CompletableFuture.allOf(
                apiAgent, uiAgent, dataAgent
        ).join();

        System.out.println("Total execution: " +
                (System.currentTimeMillis() - start) + " ms");
    }

    static void runAgent(String name, int duration) {
        try {
            System.out.println(name + " started");
            Thread.sleep(duration);
            System.out.println(name + " completed");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }
}