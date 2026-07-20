package com.scorm.elevate.service.quizImportService;

import com.scorm.elevate.dtos.quizImport.QuizImportOptionDto;
import com.scorm.elevate.dtos.quizImport.QuizImportQuestionDto;
import com.scorm.elevate.dtos.quizImport.QuizImportResponseDto;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Parses uploaded quiz packages into a normalized quiz so admins can prefill the
 * course-creation and SCORM quiz builders instead of typing questions by hand.
 * Supports IMS QTI 1.2 assessment packages (a .zip containing assessment.xml).
 */
@Slf4j
@Service
public class QuizImportService {

	public QuizImportResponseDto parse(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new BadRequestException("Quiz file cannot be empty");
		}

		String qtiXml = extractQtiXml(file);
		if (qtiXml == null) {
			throw new BadRequestException(
					"No QTI assessment was found in the uploaded package. Upload a QTI (.zip) export.");
		}

		Document doc = parseXml(qtiXml);
		Element assessment = firstByTag(doc.getDocumentElement(), "assessment");
		if (assessment == null) {
			throw new BadRequestException("The uploaded file is not a recognizable QTI assessment.");
		}

		String title = attr(assessment, "title");
		List<QuizImportQuestionDto> questions = new ArrayList<>();

		NodeList items = assessment.getElementsByTagName("item");
		for (int i = 0; i < items.getLength(); i++) {
			Element item = (Element) items.item(i);
			QuizImportQuestionDto question = parseItem(item);
			if (question != null) {
				questions.add(question);
			}
		}

		if (questions.isEmpty()) {
			throw new BadRequestException("No questions could be read from the uploaded quiz.");
		}

		return new QuizImportResponseDto(
				title != null && !title.isBlank() ? title : "Imported Quiz",
				null, // QTI 1.2 has no reliable passing threshold; the builder keeps its own default
				questions.size(),
				questions
		);
	}

	private QuizImportQuestionDto parseItem(Element item) {
		String prompt = readPrompt(item);
		if (prompt == null || prompt.isBlank()) {
			// Fall back to the item title so a malformed prompt doesn't drop the question.
			prompt = attr(item, "title");
		}
		if (prompt == null || prompt.isBlank()) {
			return null;
		}

		// The idents of the correct option(s), from resprocessing/.../varequal.
		List<String> correctIdents = new ArrayList<>();
		NodeList varequals = item.getElementsByTagName("varequal");
		for (int v = 0; v < varequals.getLength(); v++) {
			String ident = text(varequals.item(v));
			if (ident != null && !ident.isBlank()) {
				correctIdents.add(ident.trim());
			}
		}

		List<QuizImportOptionDto> options = new ArrayList<>();
		String correctAnswer = null;
		NodeList labels = item.getElementsByTagName("response_label");
		for (int l = 0; l < labels.getLength(); l++) {
			Element label = (Element) labels.item(l);
			String ident = attr(label, "ident");
			String optionText = readMattext(label);
			if (optionText == null || optionText.isBlank()) {
				continue;
			}
			boolean correct = ident != null && correctIdents.contains(ident.trim());
			options.add(new QuizImportOptionDto(optionText, correct));
			if (correct && correctAnswer == null) {
				correctAnswer = optionText;
			}
		}

		if (options.isEmpty()) {
			return null;
		}

		return new QuizImportQuestionDto(prompt.trim(), options, correctAnswer);
	}

	/** The prompt is the <material> that is a direct child of <presentation> (not inside a response_label). */
	private String readPrompt(Element item) {
		Element presentation = firstByTag(item, "presentation");
		if (presentation == null) {
			return null;
		}
		NodeList materials = presentation.getElementsByTagName("material");
		for (int m = 0; m < materials.getLength(); m++) {
			Node material = materials.item(m);
			Node parent = material.getParentNode();
			if (parent != null && localName(parent.getNodeName()).equals("presentation")) {
				String value = readMattextFrom((Element) material);
				if (value != null && !value.isBlank()) {
					return value;
				}
			}
		}
		return null;
	}

	private String readMattext(Element scope) {
		return readMattextFrom(scope);
	}

	private String readMattextFrom(Element scope) {
		NodeList mattexts = scope.getElementsByTagName("mattext");
		if (mattexts.getLength() == 0) {
			return null;
		}
		return text(mattexts.item(0));
	}

	// ── XML helpers ──────────────────────────────────────────────

	private Document parseXml(String xml) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(false); // QTI uses a default namespace; plain tag names are simpler
			// Harden against XXE — this is untrusted uploaded content.
			factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
			factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
			factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
			factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
			DocumentBuilder builder = factory.newDocumentBuilder();
			return builder.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			log.warn("Failed to parse quiz XML: {}", e.getMessage());
			throw new BadRequestException("The uploaded quiz file could not be read as valid XML.");
		}
	}

	/** Reads the zip and returns the QTI assessment XML, or null if none is present. */
	private String extractQtiXml(MultipartFile file) {
		Map<String, String> entries = new LinkedHashMap<>();
		try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(file.getBytes()))) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				if (entry.isDirectory()) {
					continue;
				}
				String name = entry.getName().toLowerCase(Locale.ROOT);
				if (name.endsWith(".xml")) {
					entries.put(entry.getName(), new String(zis.readAllBytes(), StandardCharsets.UTF_8));
				}
			}
		} catch (Exception e) {
			// Not a zip — maybe a bare assessment.xml was uploaded.
			try {
				String raw = new String(file.getBytes(), StandardCharsets.UTF_8);
				return raw.contains("questestinterop") ? raw : null;
			} catch (Exception ignored) {
				throw new BadRequestException("Could not read the uploaded quiz file.");
			}
		}

		// Prefer any XML that is actually a QTI assessment.
		for (String xml : entries.values()) {
			if (xml.contains("questestinterop") && xml.contains("<item")) {
				return xml;
			}
		}
		for (String xml : entries.values()) {
			if (xml.contains("questestinterop")) {
				return xml;
			}
		}
		return null;
	}

	private Element firstByTag(Element scope, String tag) {
		NodeList list = scope.getElementsByTagName(tag);
		return list.getLength() > 0 ? (Element) list.item(0) : null;
	}

	private String attr(Element el, String name) {
		String value = el.getAttribute(name);
		return value != null ? value.trim() : null;
	}

	private String text(Node node) {
		return node != null && node.getTextContent() != null ? node.getTextContent().trim() : null;
	}

	private String localName(String nodeName) {
		if (nodeName == null) {
			return "";
		}
		int colon = nodeName.indexOf(':');
		return colon >= 0 ? nodeName.substring(colon + 1) : nodeName;
	}
}
