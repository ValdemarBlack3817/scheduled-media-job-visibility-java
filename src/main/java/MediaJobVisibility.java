import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class MediaJobVisibility {
    record MediaAsset(String assetId, String courseId, String creatorId) {}
    record ProcessingJob(String jobId, MediaAsset asset, boolean completed, String detail) {}
    record DeliveryDecision(String jobId, boolean delivered, String message) {}

    private final InfraiErrors errors;

    public MediaJobVisibility(InfraiErrors errors) {
        this.errors = errors;
    }

    public DeliveryDecision observe(ProcessingJob job) {
        if (job.completed()) {
            return new DeliveryDecision(job.jobId(), true, "delivered to " + job.asset().creatorId());
        }
        String payload = "{\"exception\":{\"job_id\":\"" + job.jobId()
                + "\",\"asset_id\":\"" + job.asset().assetId()
                + "\",\"course_id\":\"" + job.asset().courseId()
                + "\",\"detail\":\"" + job.detail() + "\"}}";
        errors.capture(payload);
        return new DeliveryDecision(job.jobId(), false, "failure captured for " + job.asset().creatorId());
    }

    public static void main(String[] args) {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("Set INFRAI_API_KEY before the runnable example.");
        }
        InfraiErrors errors = new InfraiErrors(key);
        MediaAsset lesson = new MediaAsset("asset-course-7", "course-7", "creator-12");
        ProcessingJob job = new ProcessingJob("job-2026-10-23", lesson, false, "transcode did not complete");
        System.out.println(new MediaJobVisibility(errors).observe(job));
    }

    static final class InfraiErrors {
        private final String key;
        private final HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10)).build();

        InfraiErrors(String key) { this.key = key; }

        void capture(String exceptionPayload) {
            int attempt = 0;
            while (true) {
                try {
                    HttpRequest request = HttpRequest.newBuilder()
                            .uri(URI.create("https://api.infrai.cc/v1/errors/capture"))
                            .timeout(Duration.ofSeconds(30))
                            .header("Authorization", "Bearer " + key)
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(exceptionPayload))
                            .build();
                    HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                    String body = response.body();
                    if (!body.contains("\"ok\":true")) {
                        throw new IllegalStateException("Infrai error envelope: " + body);
                    }
                    return;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("capture interrupted", e);
                } catch (IOException e) {
                    throw new IllegalStateException("capture transport failed", e);
                } catch (IllegalStateException e) {
                    if (attempt++ >= 3) throw e;
                    try { Thread.sleep(200L * (1L << attempt)); }
                    catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("capture interrupted", interrupted);
                    }
                }
            }
        }
    }
}
