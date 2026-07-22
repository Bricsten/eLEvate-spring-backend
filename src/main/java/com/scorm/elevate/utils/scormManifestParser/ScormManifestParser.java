package com.scorm.elevate.utils.scormManifestParser;

import com.scorm.elevate.dtos.scormContent.ScormManifestMetadataDto;
import com.scorm.elevate.dtos.scormContent.ScormManifestResourceDto;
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
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Slf4j
@Component
public class ScormManifestParser {

	public ScormManifestMetadataDto parse(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new BadRequestException("SCORM package ZIP cannot be empty");
		}

		if (!isZip(file)) {
			throw new BadRequestException("Only SCORM ZIP archives are supported");
		}

		try {
			ZipPayload payload = readZip(file.getBytes());
			String manifestEntryName = findManifestEntryName(payload.entryNames());
			if (manifestEntryName == null) {
				throw new BadRequestException("imsmanifest.xml not found");
			}

			String manifestXml = payload.entryContent(manifestEntryName);
			if (manifestXml == null || manifestXml.isBlank()) {
				throw new BadRequestException("imsmanifest.xml is empty");
			}

			Document document = secureDocumentBuilderFactory().newDocumentBuilder()
					.parse(new ByteArrayInputStream(manifestXml.getBytes(StandardCharsets.UTF_8)));
			document.getDocumentElement().normalize();

			String identifier = document.getDocumentElement().getAttribute("identifier");
			String title = textOfFirst(document, "title");
			String description = textOfFirst(document, "description");
			String schemaVersion = textOfFirst(document, "schemaversion", "schemaVersion");
			ScormVersionType version = detectVersion(schemaVersion);
			ManifestDetails manifestDetails = extractManifestDetails(document, payload.entryNames());

			return new ScormManifestMetadataDto(
					identifier == null || identifier.isBlank() ? null : identifier.trim(),
					title == null || title.isBlank() ? null : title.trim(),
					description == null || description.isBlank() ? null : description.trim(),
					manifestDetails.launchFile(),
					version,
					manifestDetails.resourceCount(),
					manifestXml,
					manifestDetails.resources()
			);
		} catch (BadRequestException e) {
			throw e;
		} catch (Exception e) {
			log.warn("Failed to parse SCORM manifest: {}", e.getMessage());
			throw new BadRequestException("Failed to parse imsmanifest.xml: " + e.getMessage());
		}
	}

	private ManifestDetails extractManifestDetails(Document document, Set<String> entryNames) {
		NodeList resources = document.getElementsByTagNameNS("*", "resource");
		int resourceCount = resources != null ? resources.getLength() : 0;
		String launchFile = null;
		Map<String, String> resourceHrefByIdentifier = new HashMap<>();
		java.util.List<ScormManifestResourceDto> resourceDtos = new java.util.ArrayList<>();

		for (int i = 0; i < resourceCount; i++) {
			Node node = resources.item(i);
			if (node instanceof Element element) {
				String href = element.getAttribute("href");
				String identifier = element.getAttribute("identifier");
				String resourceType = element.getAttribute("type");
				String scormType = readScormType(element);
				String title = element.getAttribute("title");
				if (title == null || title.isBlank()) {
					title = href;
				}
				resourceDtos.add(new ScormManifestResourceDto(
						identifier == null || identifier.isBlank() ? null : identifier.trim(),
						href == null || href.isBlank() ? null : normalizeZipPath(href),
						title == null || title.isBlank() ? null : title.trim(),
						resourceType == null || resourceType.isBlank() ? null : resourceType.trim(),
						scormType == null || scormType.isBlank() ? null : scormType.trim()
				));
				if (identifier != null && !identifier.isBlank() && href != null && !href.isBlank()) {
					resourceHrefByIdentifier.put(identifier.trim(), normalizeZipPath(href));
				}
				if ((launchFile == null || launchFile.isBlank()) && href != null && !href.isBlank()) {
					launchFile = normalizeZipPath(href);
				}
			}
		}

		String resolvedFromOrganization = resolveLaunchFromOrganizations(document, resourceHrefByIdentifier);
		if (resolvedFromOrganization != null && !resolvedFromOrganization.isBlank()) {
			launchFile = resolvedFromOrganization;
		}

		if ((launchFile == null || launchFile.isBlank()) && !resourceDtos.isEmpty()) {
			launchFile = resourceDtos.stream()
					.map(ScormManifestResourceDto::href)
					.filter(href -> href != null && !href.isBlank())
					.findFirst()
					.orElse(null);
		}

		if (launchFile != null && !launchFile.isBlank() && !entryNames.contains(launchFile)) {
			String normalized = normalizeZipPath(launchFile);
			if (entryNames.contains(normalized)) {
				launchFile = normalized;
			}
		}

		return new ManifestDetails(launchFile, resourceCount, resourceDtos);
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

	private String readScormType(Element element) {
		String scormType = element.getAttributeNS("http://www.adlnet.org/xsd/adlcp_rootv1p2", "scormtype");
		if (scormType == null || scormType.isBlank()) {
			scormType = element.getAttributeNS("http://www.adlnet.org/xsd/adlcp_v1p3", "scormType");
		}
		if (scormType == null || scormType.isBlank()) {
			scormType = element.getAttribute("adlcp:scormtype");
		}
		if (scormType == null || scormType.isBlank()) {
			scormType = element.getAttribute("adlcp:scormType");
		}
		return scormType;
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

	private ZipPayload readZip(byte[] bytes) throws java.io.IOException {
		Set<String> names = new HashSet<>();
		java.util.Map<String, byte[]> contents = new java.util.HashMap<>();

		try (java.io.InputStream inputStream = new ByteArrayInputStream(bytes);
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

	private record ZipPayload(Set<String> entryNames, java.util.Map<String, byte[]> contents) {
		String entryContent(String name) {
			byte[] bytes = contents.get(normalize(name));
			return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
		}

		private String normalize(String value) {
			return value.replace("\\", "/").replaceFirst("^/+", "");
		}
	}

	private record ManifestDetails(String launchFile, int resourceCount, java.util.List<ScormManifestResourceDto> resources) {}
}
