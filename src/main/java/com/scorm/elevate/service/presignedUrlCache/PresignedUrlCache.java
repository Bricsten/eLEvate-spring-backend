package com.scorm.elevate.service.presignedUrlCache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Caches presigned object URLs.
 *
 * <p>Signing is deterministic work over a key and an expiry, and the result is
 * valid for as long as it says it is -- so signing the same key again a second
 * later produces an equivalent URL for no benefit. An assignment list with ten
 * submissions of three files each signed thirty URLs on every load, and every
 * reload signed them again.
 *
 * <p>Entries are held for less than the URL's own lifetime, so a cached URL can
 * never be handed out close enough to its expiry to break in the browser.
 */
@Slf4j
@Service
public class PresignedUrlCache {

	private record Entry(String url, Instant expiresAt) {
		boolean isFresh() {
			return Instant.now().isBefore(expiresAt);
		}
	}

	private final Map<String, Entry> cache = new ConcurrentHashMap<>();

	/**
	 * Above this the map is cleared rather than grown.
	 *
	 * <p>Blunt, but bounded: the cost of a miss is one signature, and an unbounded
	 * map on a long-running server is a leak. Objects are keyed by path, so a
	 * busy platform would otherwise accumulate an entry per file forever.
	 */
	private static final int MAX_ENTRIES = 10_000;

	/**
	 * Returns a cached URL, or signs one and caches it.
	 *
	 * @param cacheKey identifies the object and the kind of link wanted, since the
	 *                 same object can be signed with different lifetimes
	 * @param ttl      how long this entry may be reused; must be comfortably
	 *                 shorter than the signed URL's own validity
	 */
	public String get(String cacheKey, Duration ttl, Supplier<String> sign) {
		if (cacheKey == null || cacheKey.isBlank()) {
			return sign.get();
		}

		Entry existing = cache.get(cacheKey);
		if (existing != null && existing.isFresh()) {
			return existing.url();
		}

		String url = sign.get();
		if (url == null || url.isBlank()) {
			return url;
		}

		if (cache.size() >= MAX_ENTRIES) {
			log.info("Presigned URL cache reached {} entries; clearing", MAX_ENTRIES);
			cache.clear();
		}

		cache.put(cacheKey, new Entry(url, Instant.now().plus(ttl)));
		return url;
	}

	/** Drops an object's cached links, for when it is replaced or removed. */
	public void invalidate(String objectKey) {
		if (objectKey == null || objectKey.isBlank()) {
			return;
		}
		cache.keySet().removeIf(key -> key.startsWith(objectKey + "|"));
	}

	public void clear() {
		cache.clear();
	}

	/** Exposed for tests and diagnostics. */
	public int size() {
		return cache.size();
	}
}
