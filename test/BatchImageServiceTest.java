import java.util.List;

public final class BatchImageServiceTest {
    public static void main(String[] args) {
        BatchImageService service = new BatchImageService(null, "devtools-images");
        BatchImageService.ImageJob accepted = new BatchImageService.ImageJob("build-1", "https://assets.example.dev/a.png", 800, 400);
        BatchImageService.ImageJob rejected = new BatchImageService.ImageJob("build-2", "http://assets.example.dev/b.png", 800, 400);
        check(service.decide(accepted) == BatchImageService.Decision.ACCEPT, "HTTPS image should be accepted");
        check(service.decide(rejected) == BatchImageService.Decision.REJECT, "non-HTTPS image should be rejected");
        System.out.println("BatchImageServiceTest passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
