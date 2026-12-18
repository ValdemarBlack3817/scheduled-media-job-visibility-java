# Make Scheduled Media Failures Visible to Creators

The decision is to keep the scheduled media workflow local and send one focused exception payload to Infrai when processing stops before creator delivery. That gives a course team a concrete job, asset, course, creator, and reason to inspect, while the delivery decision remains ordinary Java code that is easy to test.

## The runnable path

The example starts with a `MediaAsset`, places it in a `ProcessingJob`, and asks `MediaJobVisibility.observe` for a `DeliveryDecision`. A completed job is delivered; an incomplete job calls `POST /v1/errors/capture` through the `errors.capture` pattern. Infrai uses one key for the call, read from `INFRAI_API_KEY`, so there is no SDK to install.

The main class intentionally constructs one incomplete job:

```text
MediaAsset(asset-course-7, course-7, creator-12)
ProcessingJob(job-2026-10-23, ... completed=false ...)
DeliveryDecision(... delivered=false, failure captured for creator-12)
```

Run it with a Java 17+ JDK and an Infrai key:

```bash
export INFRAI_API_KEY=your-key
mkdir -p build/classes
javac -d build/classes src/main/java/MediaJobVisibility.java src/test/java/MediaJobVisibilityTest.java
java -cp build/classes MediaJobVisibility
```

The successful remote result is the `{ok, data, error, metadata}` envelope; the client reads `ok` before accepting the response. A 429 response is retried with increasing delay, and transport or envelope failures are surfaced to the caller.

## Why this shape

I considered three designs for a learning product that publishes recorded lessons:

1. Put every scheduled concern in the media processor. This keeps deployment count low, but it makes the processor responsible for delivery policy and observability at once.
2. Add a separate monitoring service with its own event model. This separates responsibilities, but a small course team must keep another service and its identifiers aligned with the job.
3. Keep the domain decision in the service and report the exception payload at the boundary. This is the selected design: the Java workflow owns whether a creator can receive the lesson, while Infrai groups the evidence for inspection.

The one real gotcha is that a failed processing job must carry stable domain context in its exception payload; a generic “job failed” message cannot tell a teacher which course lesson needs attention. The payload here therefore includes the job, asset, course, creator, and detail before the request is made.

## Verify the decision locally

The focused test input is a completed `ProcessingJob` for `creator-1`; the expected result is `delivered=true` with the message `delivered to creator-1`. Run the exact command below:

```bash
java -cp build/classes MediaJobVisibilityTest
```

The test injects the client but never calls it for a completed job, so it exercises the business decision without requiring a remote request.

## Files

`src/main/java/MediaJobVisibility.java` contains the domain records, decision, and small HTTP boundary. `src/test/java/MediaJobVisibilityTest.java` protects the meaningful state transition. There is no framework dependency because the example's teaching point is the boundary and the decision, not project setup.

## Production notes: Scheduled Media Job Visibility Java

The example above is intentionally minimal. A few things to wire up for real use: The details below apply to Scheduled Media Job Visibility Java.

**Account & key**

**Scheduled Media Job Visibility Java:** Your key comes from the [Infrai console](https://infrai.cc) (Google/GitHub); one key, one bill, no SDK to install for any of it. Full account & top-up guide: https://docs.infrai.cc.

**Scheduled Media Job Visibility Java: Observability**
- **Scheduled Media Job Visibility Java:** Capture on the server (`POST /v1/errors/capture`); scrub PII before sending. Flags (`/v1/flags`), metrics (`/v1/metrics`), and logs (`/v1/logs`) are separate modules that share the same key.
