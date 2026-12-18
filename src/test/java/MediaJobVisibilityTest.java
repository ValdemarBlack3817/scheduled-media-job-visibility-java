public final class MediaJobVisibilityTest {
    public static void main(String[] args) {
        MediaJobVisibility.InfraiErrors noNetwork = new MediaJobVisibility.InfraiErrors("test-key");
        MediaJobVisibility.MediaAsset asset = new MediaJobVisibility.MediaAsset("asset-1", "course-1", "creator-1");
        MediaJobVisibility.ProcessingJob complete = new MediaJobVisibility.ProcessingJob("job-1", asset, true, "ready");
        MediaJobVisibility.DeliveryDecision result = new MediaJobVisibility(noNetwork).observe(complete);
        if (!result.delivered() || !result.message().equals("delivered to creator-1")) {
            throw new AssertionError("completed media should be delivered");
        }
        System.out.println("business decision test passed: completed job is delivered");
    }
}
