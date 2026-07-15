package com.scorm.elevate.utils.scormZipValidator;

import com.scorm.elevate.dtos.scormContent.ScormZipValidationResponseDto;
import com.scorm.elevate.enums.ScormVersionType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Slf4j
@Component
public class ScormZipValidator {

	public ScormZipValidationResponseDto validate(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new BadRequestException("SCORM package ZIP cannot be empty");
		}

		if (!isZip(file)) {
			throw new BadRequestException("Only SCORM ZIP archives are supported for validation");
		}

		try {
			ZipPayload payload = readZip(file.getBytes());
			return inspect(payload);
		} catch (IOException e) {
			throw new BadRequestException("Unable to read SCORM ZIP: " + e.getMessage());
		}
	}

	public void ensureValid(MultipartFile file) {
		ScormZipValidationResponseDto validation = validate(file);
		if (!validation.valid()) {
			throw new BadRequestException("Invalid SCORM package: " + String.join("; ", validation.errors()));
		}
	}

	private ScormZipValidationResponseDto inspect(ZipPayload payload) {
		List<String> warnings = new ArrayList<>();
		List<String> errors = new ArrayList<>();

		String manifestEntryName = findManifestEntryName(payload.entryNames());
		if (manifestEntryName == null) {
			if (containsNestedZip(payload.entryNames())) {
				errors.add("Nested ZIP archives are not supported. Upload the actual SCORM package ZIP, not a ZIP collection.");
			} else {
				errors.add("imsmanifest.xml not found");
			}
			return new ScormZipValidationResponseDto(false, null, null, null, null, payload.entryNames().size(), warnings, errors);
		}

		String manifestXml = payload.entryContent(manifestEntryName);
		if (manifestXml == null || manifestXml.isBlank()) {
			errors.add("imsmanifest.xml is empty");
			return new ScormZipValidationResponseDto(false, null, null, null, null, payload.entryNames().size(), warnings, errors);
		}

		try {
			Document document = secureDocumentBuilderFactory().newDocumentBuilder()
					.parse(new ByteArrayInputStream(manifestXml.getBytes(StandardCharsets.UTF_8)));
			document.getDocumentElement().normalize();

			String identifier = document.getDocumentElement().getAttribute("identifier");
			String title = textOfFirst(document, "title");
			String schemaversion = textOfFirst(document, "schemaversion", "schemaVersion");
			ScormVersionType detectedVersion = detectVersion(schemaversion);

			ManifestDetails details = extractManifestDetails(document, payload.entryNames());
			if (details.launchFile == null || details.launchFile.isBlank()) {
				errors.add("No launch file could be resolved from imsmanifest.xml");
			} else if (!payload.containsEntry(details.launchFile)) {
				errors.add("Launch file referenced in imsmanifest.xml was not found in the ZIP: " + details.launchFile);
			}

			if (details.resourceCount == 0) {
				warnings.add("No SCORM resources were declared in the manifest");
			}

			boolean valid = errors.isEmpty();
			return new ScormZipValidationResponseDto(
					valid,
					identifier == null || identifier.isBlank() ? null : identifier,
					title == null || title.isBlank() ? null : title,
					details.launchFile,
					detectedVersion,
					details.resourceCount,
					warnings,
					errors
			);
		} catch (Exception e) {
			log.warn("SCORM manifest validation failed: {}", e.getMessage());
			errors.add("Failed to parse imsmanifest.xml: " + e.getMessage());
			return new ScormZipValidationResponseDto(false, null, null, null, null, payload.entryNames().size(), warnings, errors);
		}
	}

	private ManifestDetails extractManifestDetails(Document document, Set<String> entryNames) {
		NodeList resources = document.getElementsByTagNameNS("*", "resource");
		int resourceCount = resources != null ? resources.getLength() : 0;
		String launchFile = null;
		Map<String, String> resourceHrefByIdentifier = new HashMap<>();

		for (int i = 0; i < resourceCount; i++) {
			Node node = resources.item(i);
			if (node instanceof Element element) {
				String href = element.getAttribute("href");
				String identifier = element.getAttribute("identifier");
				if (href != null && !href.isBlank() && launchFile == null) {
					launchFile = normalizeZipPath(href);
				}
				if (identifier != null && !identifier.isBlank() && href != null && !href.isBlank()) {
					resourceHrefByIdentifier.put(identifier.trim(), normalizeZipPath(href));
				}
			}
		}

		String organizationLaunchFile = resolveLaunchFromOrganizations(document, resourceHrefByIdentifier);
		if (organizationLaunchFile != null && !organizationLaunchFile.isBlank()) {
			launchFile = organizationLaunchFile;
		}

		if ((launchFile == null || launchFile.isBlank()) && document.getElementsByTagNameNS("*", "item").getLength() > 0) {
			Node item = document.getElementsByTagNameNS("*", "item").item(0);
			if (item instanceof Element element) {
				String identifierRef = element.getAttribute("identifierref");
				if (identifierRef != null && !identifierRef.isBlank()) {
					launchFile = findResourceHrefByIdentifier(document, identifierRef);
				}
			}
		}

		if (launchFile != null && !launchFile.isBlank() && !entryNames.contains(launchFile)) {
			String normalized = normalizeZipPath(launchFile);
			if (entryNames.contains(normalized)) {
				launchFile = normalized;
			}
		}

		return new ManifestDetails(launchFile, resourceCount);
	}

	private String resolveLaunchFromOrganizations(Document document, Map<String, String> resourceHrefByIdentifier) {
		NodeList organizations = document.getElementsByTagNameNS("*", "organization");
		if (organizations == null || organizations.getLength() == 0) {
			return null;
		}

		String defaultOrganizationId = document.getDocumentElement().getAttribute("default");
		NodeList organizationsNodes = document.getElementsByTagNameNS("*", "organizations");
		if (organizationsNodes != null && organizationsNodes.getLength() > 0 && organizationsNodes.item(0) instanceof Element organizationsElement) {
			String explicitDefault = organizationsElement.getAttribute("default");
			if (explicitDefault != null && !explicitDefault.isBlank()) {
				defaultOrganizationId = explicitDefault;
			}
		}
		Element selectedOrganization = null;
		for (int i = 0; i < organizations.getLength(); i++) {
			Node node = organizations.item(i);
			if (node instanceof Element element) {
				if (selectedOrganization == null) {
					selectedOrganization = element;
				}
				String identifier = element.getAttribute("identifier");
				if (defaultOrganizationId != null && !defaultOrganizationId.isBlank() && defaultOrganizationId.equals(identifier)) {
					selectedOrganization = element;
					break;
				}
			}
		}

		if (selectedOrganization == null) {
			return null;
		}

		NodeList items = selectedOrganization.getElementsByTagNameNS("*", "item");
		for (int i = 0; i < items.getLength(); i++) {
			Node node = items.item(i);
			if (node instanceof Element element) {
				String identifierRef = element.getAttribute("identifierref");
				if (identifierRef != null && !identifierRef.isBlank()) {
					String href = resourceHrefByIdentifier.get(identifierRef.trim());
					if (href != null && !href.isBlank()) {
						return normalizeZipPath(href);
					}
				}
			}
		}

		return null;
	}

	private String findResourceHrefByIdentifier(Document document, String identifierRef) {
		NodeList resources = document.getElementsByTagNameNS("*", "resource");
		for (int i = 0; i < resources.getLength(); i++) {
			Node node = resources.item(i);
			if (node instanceof Element element) {
				if (identifierRef.equals(element.getAttribute("identifier"))) {
					String href = element.getAttribute("href");
					if (href != null && !href.isBlank()) {
						return normalizeZipPath(href);
					}
				}
			}
		}
		return null;
	}

	private String textOfFirst(Document document, String... localNames) {
		for (String localName : localNames) {
			NodeList nodes = document.getElementsByTagNameNS("*", localName);
			if (nodes != null && nodes.getLength() > 0) {
				String text = nodes.item(0).getTextContent();
				if (text != null && !text.isBlank()) {
					return text.trim();
				}
			}
		}
		return null;
	}

	private ScormVersionType detectVersion(String schemaVersion) {
		if (schemaVersion == null) {
			return ScormVersionType.SCORM_12;
		}

		String value = schemaVersion.trim().toLowerCase();
		if (value.contains("2004")) {
			return ScormVersionType.SCORM_2004;
		}
		return ScormVersionType.SCORM_12;
	}

	private String findManifestEntryName(Set<String> entryNames) {
		return entryNames.stream()
				.filter(name -> name.equalsIgnoreCase("imsmanifest.xml") || name.toLowerCase().endsWith("/imsmanifest.xml"))
				.findFirst()
				.orElse(null);
	}

	private ZipPayload readZip(byte[] bytes) throws IOException {
		Set<String> names = new HashSet<>();
		java.util.Map<String, byte[]> contents = new java.util.HashMap<>();

		try (InputStream inputStream = new ByteArrayInputStream(bytes);
		     ZipInputStream zipInputStream = new ZipInputStream(inputStream)) {
			ZipEntry entry;
			while ((entry = zipInputStream.getNextEntry()) != null) {
				if (entry.isDirectory()) {
					continue;
				}

				String normalizedName = normalizeZipPath(entry.getName());
				names.add(normalizedName);
				contents.put(normalizedName, zipInputStream.readAllBytes());
			}
		}
		return new ZipPayload(names, contents);
	}

	private boolean isZip(MultipartFile file) {
		String mimeType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
		String name = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
		return mimeType.contains("zip") || name.endsWith(".zip");
	}

	private boolean containsNestedZip(Set<String> entryNames) {
		return entryNames.stream().anyMatch(name -> name.toLowerCase().endsWith(".zip"));
	}

	private String normalizeZipPath(String path) {
		return path.replace("\\", "/").replaceFirst("^/+", "");
	}

	private DocumentBuilderFactory secureDocumentBuilderFactory() throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
		factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
		factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
		factory.setExpandEntityReferences(false);
		return factory;
	}

	private record ZipPayload(Set<String> entryNames, Map<String, byte[]> contents) {
		String entryContent(String name) {
			byte[] bytes = contents.get(normalize(name));
			return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
		}

		boolean containsEntry(String name) {
			return entryNames.contains(normalize(name));
		}

		private String normalize(String value) {
			return value.replace("\\", "/").replaceFirst("^/+", "");
		}
	}

	private record ManifestDetails(String launchFile, int resourceCount) {}
}
