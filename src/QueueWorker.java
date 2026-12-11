import java.util.List;

public final class QueueWorker {
    public static void main(String[] args) throws Exception {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("INFRAI_API_KEY is required");
        String baseUrl = System.getenv().getOrDefault("INFRAI_BASE_URL", "https://api.infrai.cc");
        InfraiClient client = new InfraiClient(key, baseUrl);
        BatchImageService service = new BatchImageService(client, "devtools-images");
        BatchImageService.RunResult result = service.process(List.of(
                new BatchImageService.ImageJob("build-101", "https://assets.example.dev/cli.png", 1200, 630)));
        System.out.println(result.buildEvents().get(result.buildEvents().size() - 1).detail());
    }
}
