package com.scorm.elevate.xapi;

import com.scorm.elevate.utils.xapiTrackerScriptBuilder.XapiTrackerScriptBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the injected tracker script: activity IDs are stable and derived from the
 * content id, the per-registration token is carried on the ingest URL (so sendBeacon
 * works), and no ingest token produces an inert no-op tracker.
 */
class XapiTrackerScriptBuilderTest {

    private XapiTrackerScriptBuilder builder;

    @BeforeEach
    void setUp() {
        builder = new XapiTrackerScriptBuilder();
        ReflectionTestUtils.setField(builder, "publicBaseUrl", "https://elevate.app");
        ReflectionTestUtils.setField(builder, "apiVersion", "v1");
    }

    @Test
    void buildsRealTrackerWithStableActivityIdAndTokenizedEndpoint() {
        UUID contentId = UUID.fromString("8f3c0000-0000-4000-8000-000000000abc");
        UUID registrationId = UUID.fromString("11111111-0000-4000-8000-000000000001");

        String script = builder.build(contentId, 2, registrationId, "tok-abc123", "Safety Training 101");

        assertThat(script).contains("https://elevate.app/activities/courses/" + contentId);
        assertThat(script).contains("https://elevate.app/api/v1/xapi/statements?token=tok-abc123");
        assertThat(script).contains(registrationId.toString());
        assertThat(script).contains("http://adlnet.gov/expapi/verbs/launched");
        assertThat(script).contains("http://adlnet.gov/expapi/verbs/completed");
        assertThat(script).contains("Safety Training 101");
    }

    @Test
    void activityIdIsStableAcrossExportsOfSameContent() {
        UUID contentId = UUID.randomUUID();
        String first = builder.build(contentId, 1, UUID.randomUUID(), "t1", "Course");
        String second = builder.build(contentId, 5, UUID.randomUUID(), "t2", "Course");

        String activityId = "https://elevate.app/activities/courses/" + contentId;
        assertThat(first).contains(activityId);
        assertThat(second).contains(activityId);
    }

    @Test
    void emitsInertTrackerWhenNoIngestToken() {
        String script = builder.build(UUID.randomUUID(), 1, UUID.randomUUID(), null, "Course");
        assertThat(script).contains("send: function() {}");
        assertThat(script).doesNotContain("/xapi/statements?token=");
    }

    @Test
    void escapesQuotesInCourseTitle() {
        String script = builder.build(UUID.randomUUID(), 1, UUID.randomUUID(), "tok", "He said \"hi\"");
        assertThat(script).contains("He said \\\"hi\\\"");
    }
}
