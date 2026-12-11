import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class BatchImageService {
    public enum Decision { ACCEPT, REJECT }

    public record ImageJob(String jobId, String image, int width, int height) {}
    public record BuildEvent(String jobId, String kind, String detail) {}
    public record ReleaseOperation(String jobId, String state) {}
    public record Diagnostic(String jobId, Decision decision, String reason) {}
    public record RunResult(List<BuildEvent> buildEvents, List<ReleaseOperation> releases,
                            List<Diagnostic> diagnostics) {}

    private final InfraiClient client;
    private final String queue;

    public BatchImageService(InfraiClient client, String queue) {
        this.client = client;
        this.queue = queue;
    }

    public Decision decide(ImageJob job) {
        return job.width() > 0 && job.height() > 0 && job.image().startsWith("https://")
                ? Decision.ACCEPT : Decision.REJECT;
    }

    public RunResult process(List<ImageJob> jobs) throws IOException, InterruptedException {
        List<BuildEvent> builds = new ArrayList<>();
        List<ReleaseOperation> releases = new ArrayList<>();
        List<Diagnostic> diagnostics = new ArrayList<>();
        int accepted = 0;
        for (ImageJob job : jobs) {
            Decision decision = decide(job);
            diagnostics.add(new Diagnostic(job.jobId(), decision,
                    decision == Decision.ACCEPT ? "validated developer-tool image" : "image must use an HTTPS URL and positive dimensions"));
            if (decision == Decision.REJECT) continue;
            accepted++;
            builds.add(new BuildEvent(job.jobId(), "queued", "image resize requested"));
            String payload = "{\"job_id\":\"" + job.jobId() + "\",\"image\":\"" + job.image()
                    + "\",\"width\":" + job.width() + ",\"height\":" + job.height() + "}";
            client.post("/v1/queue/publish", "{\"queue\":\"" + queue + "\",\"payload\":" + quote(payload) + "}", job.jobId());
            client.post("/v1/image/resize", "{\"image\":\"" + job.image() + "\",\"width\":" + job.width()
                    + ",\"height\":" + job.height() + ",\"fit\":\"contain\",\"enlarge\":false,\"format\":\"png\",\"store\":true}", job.jobId() + "-resize");
            releases.add(new ReleaseOperation(job.jobId(), "released"));
        }
        builds.add(new BuildEvent("batch", "summary", "accepted=" + accepted + ", total=" + jobs.size()));
        return new RunResult(builds, releases, diagnostics);
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
