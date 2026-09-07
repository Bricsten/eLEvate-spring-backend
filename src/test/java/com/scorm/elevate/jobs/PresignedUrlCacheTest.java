package com.scorm.elevate.jobs;

import com.scorm.elevate.service.presignedUrlCache.PresignedUrlCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Signing is pure work over a key and an expiry, so signing the same key twice
 * in a second produces an equivalent URL for nothing. A list of ten submissions
 * with three files each signed thirty URLs per load, and every reload signed the
 * same thirty again.
 */
class PresignedUrlCacheTest {

	private PresignedUrlCache cache;
	private AtomicInteger signCount;

	@BeforeEach
	void setUp() {
		cache = new PresignedUrlCache();
		signCount = new AtomicInteger();
	}

	private String sign() {
		return "https://storage/signed-" + signCount.incrementAndGet();
	}

	@Test
	void theSecondRequestForTheSameKeyIsNotSignedAgain() {
		String first = cache.get("object-a|document", Duration.ofMinutes(10), this::sign);
		String second = cache.get("object-a|document", Duration.ofMinutes(10), this::sign);

		assertThat(second).isEqualTo(first);
		assertThat(signCount.get()).isEqualTo(1);
	}

	@Test
	void differentObjectsDoNotShareAnEntry() {
		cache.get("object-a|document", Duration.ofMinutes(10), this::sign);
		cache.get("object-b|document", Duration.ofMinutes(10), this::sign);

		assertThat(signCount.get()).isEqualTo(2);
	}

	@Test
	void theSameObjectSignedForDifferentLifetimesIsCachedSeparately() {
		// A document link and a video link over the same object are not
		// interchangeable: they expire at different times.
		cache.get("object-a|document", Duration.ofMinutes(10), this::sign);
		cache.get("object-a|video", Duration.ofMinutes(45), this::sign);

		assertThat(signCount.get()).isEqualTo(2);
	}

	@Test
	void anExpiredEntryIsSignedAgain() {
		cache.get("object-a|document", Duration.ZERO, this::sign);
		cache.get("object-a|document", Duration.ofMinutes(10), this::sign);

		assertThat(signCount.get()).isEqualTo(2);
	}

	@Test
	void aFailedSignatureIsNotCached() {
		// Caching a null would serve a broken link for the whole TTL.
		cache.get("object-a|document", Duration.ofMinutes(10), () -> null);
		assertThat(cache.size()).isZero();

		String url = cache.get("object-a|document", Duration.ofMinutes(10), this::sign);
		assertThat(url).isNotNull();
	}

	@Test
	void invalidatingAnObjectDropsEveryLinkToIt() {
		cache.get("object-a|document", Duration.ofMinutes(10), this::sign);
		cache.get("object-a|video", Duration.ofMinutes(45), this::sign);
		cache.get("object-b|document", Duration.ofMinutes(10), this::sign);

		cache.invalidate("object-a");

		assertThat(cache.size()).isEqualTo(1);
	}

	@Test
	void aMissingKeyIsSignedWithoutBeingCached() {
		assertThat(cache.get(null, Duration.ofMinutes(10), this::sign)).isNotNull();
		assertThat(cache.get("", Duration.ofMinutes(10), this::sign)).isNotNull();
		assertThat(cache.size()).isZero();
	}
}
