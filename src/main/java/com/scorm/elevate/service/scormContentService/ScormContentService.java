package com.scorm.elevate.service.scormContentService;
import com.scorm.elevate.config.minioConfig.MinioConfig;
import com.scorm.elevate.dtos.scormContent.*;
import com.scorm.elevate.dtos.scormSession.CreateScormSessionRequestDto;
import com.scorm.elevate.dtos.scormSession.ScormSessionResponseDto;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.entity.scormManifest.ScormManifest;
import com.scorm.elevate.entity.scormPackageVersion.ScormPackageVersion;
import com.scorm.elevate.entity.scormPackageFile.ScormPackageFile;
import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import com.scorm.elevate.entity.scormResource.ScormResource;
import com.scorm.elevate.entity.scormSession.ScormSession;
import com.scorm.elevate.enums.*;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.mappers.scormContentMapper.ScormContentMapper;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import com.scorm.elevate.repository.scormEnrollmentRepository.ScormEnrollmentRepository;
import com.scorm.elevate.repository.scormManifestRepository.ScormManifestRepository;
import com.scorm.elevate.repository.scormPackageVersionRepository.ScormPackageVersionRepository;
import com.scorm.elevate.repository.scormPackageFileRepository.ScormPackageFileRepository;
import com.scorm.elevate.repository.scormProgressRepository.ScormProgressRepository;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import com.scorm.elevate.repository.scormSessionRepository.ScormSessionRepository;
import com.scorm.elevate.repository.scormResourceRepository.ScormResourceRepository;
import com.scorm.elevate.service.scormDraftService.ScormDraftService;
import com.scorm.elevate.service.scormSessionService.ScormSessionService;
import com.scorm.elevate.utils.scormContentSpecification.ScormContentSpecification;
import com.scorm.elevate.utils.scormManifestParser.ScormManifestParser;
import com.scorm.elevate.utils.scormPackageBuilder.ScormPackageBuilder;
import com.scorm.elevate.utils.scormViewPageBuilder.ScormViewerPageBuilder;
import com.scorm.elevate.utils.scormZipInjector.ScormZipInjector;
import com.scorm.elevate.utils.scormZipValidator.ScormZipValidator;
import com.scorm.elevate.utils.xapiTrackerScriptBuilder.XapiTrackerScriptBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
@Service
@Slf4j
public class ScormContentService {

	private final ScormContentRepository scormContentRepository;
	private final ScormContentMapper scormContentMapper;
	private final MinioConfig minioConfig;
	private final ScormManifestRepository scormManifestRepository;
	private final ScormResourceRepository scormResourceRepository;
	private final ScormPackageVersionRepository scormPackageVersionRepository;
	private final ScormPackageFileRepository scormPackageFileRepository;
	private final ScormSessionRepository scormSessionRepository;
	private final ScormEnrollmentRepository scormEnrollmentRepository;
	private final ScormProgressRepository scormProgressRepository;
	private final ScormSessionService scormSessionService;
	private final ScormDraftService scormDraftService;
	private final Executor fileUploadExecutor;
	private final ScormPackageBuilder scormPackageBuilder;
	private final ScormZipValidator scormZipValidator;
	private final ScormManifestParser scormManifestParser;
	private final ScormViewerPageBuilder scormViewerPageBuilder;
	private final ScormZipInjector scormZipInjector;
	private final ScormRegistrationRepository scormRegistrationRepository;
	private final XapiTrackerScriptBuilder xapiTrackerScriptBuilder;
	private final TransactionTemplate transactionTemplate;
	@Value("${app.public-base-url}")
	private String publicBaseUrl;

	public ScormContentService(
            ScormContentRepository scormContentRepository,
            ScormContentMapper scormContentMapper,
            MinioConfig minioConfig,
            ScormManifestRepository scormManifestRepository,
            ScormResourceRepository scormResourceRepository,
            ScormPackageVersionRepository scormPackageVersionRepository,
            ScormPackageFileRepository scormPackageFileRepository,
            ScormSessionRepository scormSessionRepository,
            ScormEnrollmentRepository scormEnrollmentRepository,
            ScormProgressRepository scormProgressRepository,
            ScormPackageBuilder scormPackageBuilder,
            ScormZipValidator scormZipValidator,
            ScormManifestParser scormManifestParser,
            ScormSessionService scormSessionService,
            ScormDraftService scormDraftService,
            ScormViewerPageBuilder scormViewerPageBuilder,
            ScormZipInjector scormZipInjector,
            ScormRegistrationRepository scormRegistrationRepository,
            XapiTrackerScriptBuilder xapiTrackerScriptBuilder,
            @Qualifier("fileUploadExecutor") Executor fileUploadExecutor,
			PlatformTransactionManager transactionManager
	) {
			this.scormContentRepository = scormContentRepository;
			this.scormContentMapper     = scormContentMapper;
			this.minioConfig             = minioConfig;
			this.scormManifestRepository = scormManifestRepository;
			this.scormResourceRepository = scormResourceRepository;
			this.scormPackageVersionRepository = scormPackageVersionRepository;
			this.scormPackageFileRepository = scormPackageFileRepository;
			this.scormSessionRepository = scormSessionRepository;
			this.scormEnrollmentRepository = scormEnrollmentRepository;
			this.scormRegistrationRepository = scormRegistrationRepository;
			this.xapiTrackerScriptBuilder = xapiTrackerScriptBuilder;
			this.scormProgressRepository = scormProgressRepository;
			this.scormSessionService = scormSessionService;
			this.scormPackageBuilder    = scormPackageBuilder;
			this.scormZipValidator      = scormZipValidator;
			this.scormManifestParser    = scormManifestParser;
			this.fileUploadExecutor     = fileUploadExecutor;
			this.scormDraftService      = scormDraftService;
			this.scormViewerPageBuilder = scormViewerPageBuilder;
			this.scormZipInjector       = scormZipInjector;
		    this.transactionTemplate = new TransactionTemplate(transactionManager);

	}

		@Transactional
		public CreateScormContentResponseDto createScormPackage(
				CreateScormContentRequestDto requestDto
		) {
			log.info("Creating SCORM package: {}", requestDto.title());

			CompletableFuture<String> thumbnailFuture = CompletableFuture.supplyAsync(
					() -> minioConfig.uploadImage(
							requestDto.thumbnail(),
							"scorm-content/thumbnails",
							"scorm_thumb",
							"Thumbnail"
					), fileUploadExecutor
			);

			CompletableFuture<String> packageFuture = CompletableFuture.supplyAsync(
					() -> uploadPackageFile(requestDto.uploadPackages(), UUID.randomUUID()),
					fileUploadExecutor
			);

			joinAndUnwrap(thumbnailFuture, packageFuture);

			ScormContent entity = scormContentMapper.toEntity(requestDto);
			entity.setThumbnail(thumbnailFuture.join());
			entity.setUploadPackages(packageFuture.join());
			entity.setSourceType("AUTHORED");
			entity.setDraftId(requestDto.draftId());
			entity.setStatus(ScormStatus.PUBLISHED);
			if (entity.getVisibility() == null) {
				entity.setVisibility(ContentVisibilityType.PRIVATE);
			}
			ScormManifestMetadataDto manifest = applyManifestMetadataIfZip(entity, requestDto.uploadPackages());

			ScormContent saved = scormContentRepository.save(entity);
			persistScormStructure(saved, manifest, thumbnailFuture.join(), packageFuture.join(), requestDto.uploadPackages(), "CREATE", null);
			log.info("SCORM package created with id: {}", saved.getId());

			return resolvePackageUrl(scormContentMapper.toDto(saved));
		}

		@Transactional(readOnly = true)
		public List<CreateScormContentResponseDto> getAllScormPackages() {
			log.info("Fetching all SCORM packages");
			return scormContentRepository.findAll()
					       .stream()
					       .map(scormContentMapper::toDto)
							.map(this::resolvePackageUrl)
							.toList();
		}

	@Transactional(readOnly = true)
	public CreateScormContentResponseDto getScormPackageById(UUID id) {
		log.info("Fetching SCORM package with id: {}", id);
		return resolvePackageUrl(scormContentMapper.toDto(findOrThrow(id)));
	}

	@Transactional(readOnly = true)
	public ScormManifestResponseDto getScormManifest(UUID scormContentId) {
		ScormManifest manifest = scormManifestRepository.findByScormContentId(scormContentId)
				.orElseThrow(() -> new NotFoundException("SCORM manifest not found for package id: " + scormContentId));

		List<ScormManifestResourceResponseDto> resources = scormResourceRepository
				.findByScormContentIdOrderByOrderIndexAsc(scormContentId)
				.stream()
				.map(resource -> new ScormManifestResourceResponseDto(
						resource.getId(),
						resource.getResourceIdentifier(),
						resource.getHref(),
						resource.getResourceType(),
						resource.getScormType(),
						resource.getTitle(),
						resource.isLaunchable(),
						resource.getOrderIndex()
				))
				.toList();

		return new ScormManifestResponseDto(
				manifest.getId(),
				manifest.getScormContentId(),
				manifest.getIdentifier(),
				manifest.getTitle(),
				manifest.getDescription(),
				manifest.getLaunchFile(),
				manifest.getScormVersion(),
				manifest.getResourceCount(),
				manifest.getRawManifestXml(),
				resources,
				manifest.getCreatedAt(),
				manifest.getUpdatedAt()
		);
	}

    @Transactional(readOnly = true)
    public List<ScormPackageVersionResponseDto> getScormPackageVersions(UUID scormContentId) {
        return scormPackageVersionRepository.findByScormContentIdOrderByVersionNumberDesc(scormContentId)
                .stream()
                .map(version -> new ScormPackageVersionResponseDto(
                        version.getId(), version.getScormContentId(), version.getVersionNumber(),
                        version.getSourceType(), version.getPackageUrl(), version.getThumbnailUrl(),
                        version.getManifestIdentifier(), version.getLaunchFile(), version.getScormVersion(),
                        version.getStatus(), version.getNotes(), version.getCreatedAt(), version.getUpdatedAt()
                ))
                .map(this::resolveVersionUrls)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ScormPackageFileResponseDto> getScormPackageFiles(UUID scormContentId) {
        return scormPackageFileRepository.findByScormContentIdOrderByVersionNumberDesc(scormContentId)
                .stream()
                .map(file -> new ScormPackageFileResponseDto(
                        file.getId(), file.getScormContentId(), file.getVersionNumber(), file.getSourceType(),
                        file.getFileName(), file.getContentType(), file.getFileSizeBytes(), file.getFileUrl(),
                        file.getOriginalArchive(), file.getCreatedAt(), file.getUpdatedAt()
                ))
                .map(this::resolveFileUrl)
                .toList();
    }

		@Transactional
		public CreateScormContentResponseDto updateScormPackage(
				UUID id,
				UpdateScormContentRequestDto requestDto
		) {
			log.info("Updating SCORM package with id: {}", id);
			ScormContent entity = findOrThrow(id);

			boolean hasThumbnail = requestDto.thumbnail() != null && !requestDto.thumbnail().isEmpty();
			boolean hasPackage   = requestDto.uploadPackages() != null && !requestDto.uploadPackages().isEmpty();

			if (hasThumbnail && hasPackage) {
				String oldThumbnail = entity.getThumbnail();
				CompletableFuture<String> thumbnailFuture = CompletableFuture.supplyAsync(
						() -> {
							minioConfig.deleteByUrl(oldThumbnail);
							return minioConfig.uploadImage(
									requestDto.thumbnail(),
									"scorm-content/thumbnails",
									"scorm_thumb",
									"Thumbnail"
							);
						}, fileUploadExecutor
				);

				CompletableFuture<String> packageFuture = CompletableFuture.supplyAsync(
						() -> {
							minioConfig.deleteByKey(entity.getUploadPackages());
							return uploadPackageFile(requestDto.uploadPackages(), id);
						}, fileUploadExecutor
				);

				joinAndUnwrap(thumbnailFuture, packageFuture);
				entity.setThumbnail(thumbnailFuture.join());
				entity.setUploadPackages(packageFuture.join());

			} else {
				if (hasThumbnail) {
					minioConfig.deleteByUrl(entity.getThumbnail());
					entity.setThumbnail(minioConfig.uploadImage(
							requestDto.thumbnail(),
							"scorm-content/thumbnails",
							"scorm_thumb",
							"Thumbnail"
					));
				}
				if (hasPackage) {
					minioConfig.deleteByKey(entity.getUploadPackages());
					entity.setUploadPackages(uploadPackageFile(requestDto.uploadPackages(), id));
				}
			}

			if (requestDto.title() != null)             entity.setTitle(requestDto.title());
			if (requestDto.description() != null)       entity.setDescription(requestDto.description());
			if (requestDto.packageVersion() != null)    entity.setPackageVersion(requestDto.packageVersion());
			if (requestDto.scormVersion() != null)      entity.setScormVersion(requestDto.scormVersion());
			if (requestDto.category() != null)          entity.setCategory(requestDto.category());
			if (requestDto.difficulty() != null)        entity.setDifficulty(requestDto.difficulty());
			if (requestDto.estimatedDuration() != null) entity.setEstimatedDuration(requestDto.estimatedDuration());
			if (requestDto.tags() != null)              entity.setTags(requestDto.tags());
			if (requestDto.authorName() != null)        entity.setAuthorName(requestDto.authorName());
			if (requestDto.organization() != null)      entity.setOrganization(requestDto.organization());
			if (requestDto.language() != null)          entity.setLanguage(requestDto.language());
			if (requestDto.keywords() != null)          entity.setKeywords(requestDto.keywords());
			if (requestDto.visibility() != null)        entity.setVisibility(requestDto.visibility());
			if (requestDto.status() != null)            entity.setStatus(requestDto.status());
			ScormManifestMetadataDto manifest = hasPackage ? applyManifestMetadataIfZip(entity, requestDto.uploadPackages()) : null;

			ScormContent updated = scormContentRepository.save(entity);
			if (hasPackage) {
				persistScormStructure(
						updated, manifest,
						entity.getThumbnail(),
						entity.getUploadPackages(),
						requestDto.uploadPackages(),
						"UPDATE", null
				);
			} else {
				recordPackageSnapshot(
						updated,
						null, entity.getThumbnail(),
						entity.getUploadPackages(), null,
						"UPDATE", null
				);
			}
			log.info("SCORM package updated: {}", updated.getId());

			return resolvePackageUrl(scormContentMapper.toDto(updated));
		}

		@Transactional
		public void deleteScormPackage(UUID id) {
			log.info("Deleting SCORM package with id: {}", id);
			ScormContent entity = findOrThrow(id);

			String thumbnailUrl = entity.getThumbnail();
			String packageUrl   = entity.getUploadPackages();

			CompletableFuture<Void> deleteThumbnail = CompletableFuture.runAsync(
					() -> minioConfig.deleteByUrl(thumbnailUrl), fileUploadExecutor
			);
			CompletableFuture<Void> deletePackage = CompletableFuture.runAsync(
					() -> minioConfig.deleteByKey(packageUrl), fileUploadExecutor
			);

			CompletableFuture.allOf(deleteThumbnail, deletePackage).join();
			List<UUID> sessionIds = scormSessionRepository.findByScormContentId(id)
					.stream()
					.map(ScormSession::getId)
					.toList();
			if (!sessionIds.isEmpty()) {
				scormProgressRepository.deleteByScormSessionIdIn(sessionIds);
			}
			scormEnrollmentRepository.deleteByScormContentId(id);
			scormSessionRepository.deleteByScormContentId(id);
			scormManifestRepository.deleteByScormContentId(id);
			scormResourceRepository.deleteByScormContentId(id);
			scormPackageVersionRepository.deleteByScormContentId(id);
			scormPackageFileRepository.deleteByScormContentId(id);

			scormContentRepository.delete(entity);
			log.info("SCORM package deleted: {}", id);
		}

		@Transactional(readOnly = true)
		public PagedResponseDto<CreateScormContentResponseDto> searchScormPackages(
				ScormContentFilterDto filterDto
		) {
			log.info("Searching SCORM packages with filters: {}", filterDto);

			Sort sort = filterDto.sortDirection().equalsIgnoreCase("ASC")
					            ? Sort.by(filterDto.sortBy()).ascending()
					            : Sort.by(filterDto.sortBy()).descending();

			Pageable pageable = PageRequest.of(filterDto.page(), filterDto.size(), sort);

			Specification <ScormContent> spec = ScormContentSpecification.withFilters(
					filterDto.keyword(),
					filterDto.category(),
					filterDto.difficulty(),
					filterDto.language(),
					filterDto.visibility(),
					filterDto.status()
			);

			Page<ScormContent> page = scormContentRepository.findAll(spec, pageable);

			List<CreateScormContentResponseDto> content = page.getContent()
					                                              .stream()
					                                              .map(scormContentMapper::toDto)
					                                               .map(this::resolvePackageUrl)
					                                                .toList();

			return new PagedResponseDto<>(
					content,
					page.getNumber(),
					page.getSize(),
					page.getTotalElements(),
					page.getTotalPages(),
					page.isLast()
			);
		}

		public List<CreateScormContentResponseDto> bulkCreateScormPackages(
				BulkScormContentRequestDto requestDto
		) {
			List<MultipartFile> packages   = requestDto.uploadPackages();
			List<MultipartFile> thumbnails = requestDto.thumbnails();
			int count = packages.size();

			log.info("Bulk creating {} SCORM packages", count);

			if (count == 0) {
				throw new BadRequestException("At least one SCORM package is required for bulk upload");
			}
			if (count > 20) {
				throw new BadRequestException("Bulk upload limit exceeded. Maximum 20 packages allowed per request");
			}

			if (
					    thumbnails.size() != count    ||
					    requestDto.titles().size() != count ||
					    requestDto.authorNames().size() != count
			) {
				throw new BadRequestException(
						"All lists must have the same number of items. Got " + count + " packages."
				);
			}

			List<CreateScormContentRequestDto> requestDtos = new ArrayList <> ();
			for (int i = 0; i < count; i++) {
				requestDtos.add(new CreateScormContentRequestDto(
						requestDto.titles().get(i),
						requestDto.descriptions().get(i),
						requestDto.packageVersions().get(i),
						ScormVersionType.valueOf(requestDto.scormVersions().get(i)),
						CategoryType.valueOf(requestDto.categories().get(i)),
						DifficultyType.valueOf(requestDto.difficulties().get(i)),
						requestDto.estimatedDurations().get(i),
						requestDto.tags().get(i),
						packages.get(i),
						requestDto.authorNames().get(i),
						requestDto.organizations().get(i),
						LanguageType.valueOf(requestDto.languages().get(i)),
						requestDto.keywords().get(i),
						ContentVisibilityType.PRIVATE,
						thumbnails.get(i),
						null
				));
			}

			List<CompletableFuture<CreateScormContentResponseDto>> futures = requestDtos.stream()
					                                                                 .map(dto -> CompletableFuture.supplyAsync(
							                                                                 () -> processSingleBulkItem(dto), fileUploadExecutor
					                                                                 ))
					                                                                 .toList();

			List<CreateScormContentResponseDto> results = futures.stream()
					                                              .map(future -> {
						                                              try {
							                                              return future.join();
						                                              } catch (Exception e) {
							                                              Throwable cause = e.getCause() != null ? e.getCause() : e;
							                                              throw new BadRequestException("Bulk upload failed: " + cause.getMessage());
						                                              }
					                                              })
					                                              .toList();

			log.info("Bulk upload completed. {} packages created successfully", results.size());
			return results;
		}

		@Transactional(readOnly = true)
		public ScormContentCountDto countScormPackages() {
			log.info("Counting SCORM packages");

			CompletableFuture<Long> totalFuture     = CompletableFuture.supplyAsync(
					scormContentRepository::count, fileUploadExecutor);
			CompletableFuture<Long> draftFuture     = CompletableFuture.supplyAsync(
					() -> scormContentRepository.countByStatus(ScormStatus.DRAFT), fileUploadExecutor);
			CompletableFuture<Long> publishedFuture = CompletableFuture.supplyAsync(
					() -> scormContentRepository.countByStatus(ScormStatus.PUBLISHED), fileUploadExecutor);
			CompletableFuture<Long> archivedFuture  = CompletableFuture.supplyAsync(
					() -> scormContentRepository.countByStatus(ScormStatus.ARCHIVED), fileUploadExecutor);

			CompletableFuture.allOf(totalFuture, draftFuture, publishedFuture, archivedFuture).join();

			long total     = totalFuture.join();
			long draft     = draftFuture.join();
			long published = publishedFuture.join();
			long archived  = archivedFuture.join();

			log.info("SCORM package counts — total: {}, draft: {}, published: {}, archived: {}",
					total, draft, published, archived);

			return new ScormContentCountDto(total, draft, published, archived);
		}

	@Transactional
	public CreateScormContentResponseDto uploadScormPackage(MultipartFile packageFile) {
		log.info("Uploading SCORM package: {}", packageFile != null ? packageFile.getOriginalFilename() : "null");

		ensureZipFile(packageFile);

		ScormZipValidationResponseDto validation = scormZipValidator.validate(packageFile);
		if (!validation.valid()) {
			throw new BadRequestException("Invalid SCORM package: " + String.join("; ", validation.errors()));
		}

		ScormManifestMetadataDto manifest = scormManifestParser.parse(packageFile);

		String packageUrl = minioConfig.uploadArchive(
				packageFile, "scorm-content/packages/scorm-zips", "scorm_zip_" + UUID.randomUUID()
		);
		String thumbnailUrl = resolveThumbnailUrl(null, manifest.title());

		ScormContent entity = new ScormContent();
		entity.setSourceType("UPLOAD");
		entity.setTitle(resolveText(null, manifest.title(), fallbackFileName(packageFile), "Untitled SCORM Package"));
		entity.setDescription(resolveText(null, manifest.description(), null, "SCORM package uploaded from ZIP"));
		entity.setPackageVersion(1);
		entity.setScormVersion(manifest.scormVersion());
		entity.setCategory(CategoryType.OTHERS);
		entity.setDifficulty(DifficultyType.BEGINNER);
		entity.setEstimatedDuration(30L);
		entity.setTags(resolveText(null, manifest.launchFile(), null, "scorm,uploaded"));
		entity.setUploadPackages(packageUrl);
		entity.setManifestIdentifier(manifest.identifier());
		entity.setLaunchFile(manifest.launchFile());
		entity.setResourceCount(manifest.resourceCount());
		entity.setAuthorName("Unknown Author");
		entity.setOrganization("Unknown Organization");
		entity.setLanguage(LanguageType.ENGLISH);
		entity.setKeywords(resolveText(null, manifest.identifier(), null, "scorm"));
		entity.setThumbnail(thumbnailUrl);
		entity.setStatus(ScormStatus.DRAFT);

		ScormContent saved = scormContentRepository.save(entity);
		persistScormStructure(saved, manifest, thumbnailUrl, packageUrl, packageFile, "UPLOAD", "Uploaded SCORM ZIP package");
		log.info("SCORM package uploaded with id: {}", saved.getId());

		return resolvePackageUrl(scormContentMapper.toDto(saved));
	}

    @Transactional
	public byte[] downloadScormPackage(UUID id) {
		ScormContent content = findOrThrow(id);
		ScormPackageVersion latestVersion = scormPackageVersionRepository
				.findTopByScormContentIdOrderByVersionNumberDesc(id)
				.orElseThrow(() -> new NotFoundException("No version found for package: " + id));

		ScormRegistration registration = scormRegistrationRepository.save(
				ScormRegistration.builder()
						.scormContentId(id)
						.versionNumber(latestVersion.getVersionNumber())
						.build()
		);

		byte[] rawZip;
		boolean isFullCourse;

		if ("AUTHORED".equalsIgnoreCase(content.getSourceType()) && content.getDraftId() != null) {
			rawZip = scormDraftService.exportDraft(content.getDraftId());
			isFullCourse = true;
		} else {
			rawZip = scormPackageBuilder.buildScormZip(content);
			isFullCourse = content.getLaunchFile() != null;
		}

		String trackerJs = xapiTrackerScriptBuilder.build(
				id, latestVersion.getVersionNumber(), registration.getId()
		);

		ScormManifestResponseDto manifest = tryGetManifest(id);

		Map<String, byte[]> injections = new HashMap<>();
		if (isFullCourse) {
			String previewHtml = scormViewerPageBuilder.buildViewerHtml(
					content, manifest, "./" + content.getLaunchFile(),
					ScormViewerPageBuilder.ContentKind.SCORM_COURSE
			);
			injections.put("preview.html", previewHtml.getBytes(StandardCharsets.UTF_8));
			injections.put("xapi-tracker.js", trackerJs.getBytes(StandardCharsets.UTF_8));
			return scormZipInjector.injectOrOverwrite(rawZip, injections);
		}
        return rawZip;
    }

    @Transactional(readOnly = true)
    public List<ScormRegistrationResponseDto> fetchScormRegistrations(UUID scormContentId) {
        List<ScormRegistration> registrations = (scormContentId != null)
                ? scormRegistrationRepository.findByScormContentIdOrderByIssuedAtDesc(scormContentId)
                : scormRegistrationRepository.findAllByOrderByIssuedAtDesc();

        return registrations.stream()
                .map(r -> new ScormRegistrationResponseDto(
                        r.getId(),
                        r.getScormContentId(),
                        r.getVersionNumber(),
                        r.getIssuedTo(),
                        r.getIssuedAt()
                ))
                .toList();
    }

	@Transactional(readOnly = true)
	public String previewScormPackage(UUID id) {
		ScormContent content = findOrThrow(id);
		ScormManifestResponseDto manifest = tryGetManifest(id);

		if (content.getLaunchFile() != null) {
			return scormViewerPageBuilder.buildViewerHtml(
					content, manifest, buildAbsoluteUrl(id, "launch"),
					ScormViewerPageBuilder.ContentKind.SCORM_COURSE
			);
		}

		ScormViewerPageBuilder.ContentKind kind = resolveContentKind(content);
		return scormViewerPageBuilder.buildViewerHtml(content, null, buildAbsoluteUrl(id, "document"), kind);
	}

		@Transactional(readOnly = true)
		public String launchScormPackage(UUID id) {
			log.info("Building SCORM launch page for package id: {}", id);
			ScormContent content = findOrThrow(id);
			ScormManifestResponseDto manifest = null;
			com.scorm.elevate.dtos.scormDraft.ScormDraftResponseDto draft = null;
			try {
				manifest = getScormManifest(id);
			} catch (NotFoundException ex) {
				log.warn("No manifest found for package {} while building launch page: {}", id, ex.getMessage());
			}
			if ("AUTHORED".equalsIgnoreCase(content.getSourceType()) && content.getDraftId() != null) {
				try {
					draft = scormDraftService.getDraft(content.getDraftId());
				} catch (Exception ex) {
					log.warn("Unable to load authored draft {} for package {}: {}", content.getDraftId(), id, ex.getMessage());
				}
				return scormPackageBuilder.buildAuthoredLaunchPageHtml(content, manifest, draft);
			}
			return scormPackageBuilder.buildLaunchPageHtml(content, manifest);
		}

		@Transactional
		public ScormLaunchContextResponseDto getLaunchContext(UUID scormContentId, ScormLaunchContextRequestDto requestDto) {
			ScormContent content = findOrThrow(scormContentId);
			ScormManifestResponseDto manifest = null;
			try {
				manifest = getScormManifest(scormContentId);
			} catch (NotFoundException ex) {
				log.warn("No manifest found for launch context of package {}: {}", scormContentId, ex.getMessage());
			}

			ScormSessionResponseDto session = scormSessionService.createOrResumeSession(
					new CreateScormSessionRequestDto(scormContentId, requestDto.learnerId(), requestDto.mode())
			);

			return new ScormLaunchContextResponseDto(
					scormContentMapper.toDto(content),
					manifest,
					session,
					session.launchUrl(),
					"/api/v1/scorm-content/" + scormContentId + "/document"
			);
		}

		@Transactional(readOnly = true)
		public ScormZipValidationResponseDto validateScormPackage(MultipartFile packageFile) {
			log.info("Validating SCORM package upload: {}", packageFile != null ? packageFile.getOriginalFilename() : "null");
			return scormZipValidator.validate(packageFile);
		}

		@Transactional
		public CreateScormContentResponseDto importScormPackage(ImportScormContentRequestDto requestDto) {
			log.info("Importing SCORM package from ZIP: {}", requestDto.uploadPackages() != null ? requestDto.uploadPackages().getOriginalFilename() : "null");
			CreateScormContentResponseDto response = importScormPackageInternal(requestDto, "IMPORT", "Imported SCORM ZIP");
			log.info("Imported SCORM package saved with id: {}", response.id());
			return response;
		}

		@Transactional(readOnly = true)
		public byte[] serveDocumentBytes(UUID id) {
			ScormContent content = findOrThrow(id);
			return minioConfig.downloadBytes(content.getUploadPackages());
		}

		@Transactional(readOnly = true)
		public String resolveDocumentContentType(UUID id) {
			ScormContent content = findOrThrow(id);
			String key = content.getUploadPackages();
			String lower = key.toLowerCase();

			if (lower.endsWith(".pdf"))  return MediaType.APPLICATION_PDF_VALUE;
			if (lower.endsWith(".png"))  return MediaType.IMAGE_PNG_VALUE;
			if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return MediaType.IMAGE_JPEG_VALUE;
			if (lower.endsWith(".mp4"))  return "video/mp4";
			if (lower.endsWith(".html") || lower.endsWith(".htm")) return MediaType.TEXT_HTML_VALUE;

			return MediaType.APPLICATION_OCTET_STREAM_VALUE;
		}



		public BulkScormImportResponseDto bulkImportScormPackages(BulkScormImportRequestDto requestDto) {
			List<BulkScormImportItemResponseDto> items = new ArrayList<>();
			int successful = 0;

			for (MultipartFile uploadPackage : requestDto.uploadPackages()) {
				String fileName = uploadPackage != null ? uploadPackage.getOriginalFilename() : null;
				try {
					CreateScormContentResponseDto saved = importScormPackageInternal(
							new ImportScormContentRequestDto(
									uploadPackage,
									null,
									null,
									null,
									null,
									null,
									null,
									null,
									null,
									null,
									null,
									null,
									null,
									null,
									ScormStatus.DRAFT
							),
							"BULK_IMPORT",
							"Bulk imported SCORM ZIP"
					);
					items.add(new BulkScormImportItemResponseDto(fileName, true, "Imported successfully", saved));
					successful++;
				} catch (Exception ex) {
					String message = ex.getMessage() != null ? ex.getMessage() : "Bulk import failed";
					items.add(new BulkScormImportItemResponseDto(fileName, false, message, null));
				}
			}

			return new BulkScormImportResponseDto(items.size(), successful, items.size() - successful, items);
		}

		private CreateScormContentResponseDto importScormPackageInternal(
				ImportScormContentRequestDto requestDto,
				String sourceType,
				String notes
		) {
			if (requestDto.uploadPackages() == null || requestDto.uploadPackages().isEmpty()) {
				throw new BadRequestException("Upload package is required for SCORM import");
			}

			ScormZipValidationResponseDto validation = scormZipValidator.validate(requestDto.uploadPackages());
			if (!validation.valid()) {
				throw new BadRequestException("Invalid SCORM package: " + String.join("; ", validation.errors()));
			}

			ScormManifestMetadataDto manifest = scormManifestParser.parse(requestDto.uploadPackages());
			String packageUrl = uploadPackageFile(requestDto.uploadPackages(), UUID.randomUUID());
			String thumbnailUrl = resolveThumbnailUrl(requestDto.thumbnail(), manifest.title());

			ScormContent entity = new ScormContent();
			entity.setSourceType(sourceType != null && !sourceType.isBlank() ? sourceType : "IMPORT");
			entity.setTitle(resolveText(requestDto.title(), manifest.title(), fallbackFileName(requestDto.uploadPackages()), "Imported SCORM Package"));
			entity.setDescription(resolveText(requestDto.description(), manifest.description(), null, "Imported SCORM package"));
			entity.setPackageVersion(requestDto.packageVersion() != null ? requestDto.packageVersion() : 1);
			entity.setScormVersion(requestDto.scormVersion() != null ? requestDto.scormVersion() : manifest.scormVersion());
			entity.setCategory(requestDto.category() != null ? requestDto.category() : CategoryType.OTHERS);
			entity.setDifficulty(requestDto.difficulty() != null ? requestDto.difficulty() : DifficultyType.BEGINNER);
			entity.setEstimatedDuration(requestDto.estimatedDuration() != null ? requestDto.estimatedDuration() : 30L);
			entity.setTags(resolveText(requestDto.tags(), manifest.launchFile(), null, "scorm,imported"));
			entity.setUploadPackages(packageUrl);
			entity.setManifestIdentifier(manifest.identifier());
			entity.setLaunchFile(manifest.launchFile());
			entity.setResourceCount(manifest.resourceCount());
			entity.setAuthorName(resolveText(requestDto.authorName(), null, null, "Imported Author"));
			entity.setOrganization(resolveText(requestDto.organization(), null, null, "Imported Organization"));
			entity.setLanguage(requestDto.language() != null ? requestDto.language() : LanguageType.ENGLISH);
			entity.setKeywords(resolveText(requestDto.keywords(), manifest.identifier(), null, "scorm"));
			entity.setThumbnail(thumbnailUrl);
			entity.setStatus(requestDto.status() != null ? requestDto.status() : ScormStatus.DRAFT);

			ScormContent saved = scormContentRepository.save(entity);
			persistScormStructure(saved, manifest, thumbnailUrl, packageUrl, requestDto.uploadPackages(), sourceType, notes);
			return resolvePackageUrl(scormContentMapper.toDto(saved));
		}

		private ScormManifestMetadataDto applyManifestMetadataIfZip(ScormContent entity, MultipartFile uploadFile) {
			if (uploadFile == null || uploadFile.isEmpty()) {
				return null;
			}

			String mimeType = uploadFile.getContentType() != null ? uploadFile.getContentType().toLowerCase() : "";
			String originalName = uploadFile.getOriginalFilename() != null ? uploadFile.getOriginalFilename().toLowerCase() : "";
			boolean isZip = mimeType.contains("zip") || originalName.endsWith(".zip");
			if (!isZip) {
				return null;
			}

			ScormManifestMetadataDto manifest = scormManifestParser.parse(uploadFile);
			entity.setManifestIdentifier(manifest.identifier());
			entity.setLaunchFile(manifest.launchFile());
			entity.setResourceCount(manifest.resourceCount());
			if (entity.getScormVersion() == null && manifest.scormVersion() != null) {
				entity.setScormVersion(manifest.scormVersion());
			}
			if ((entity.getTitle() == null || entity.getTitle().isBlank()) && manifest.title() != null) {
				entity.setTitle(manifest.title());
			}
			if ((entity.getDescription() == null || entity.getDescription().isBlank()) && manifest.description() != null) {
				entity.setDescription(manifest.description());
			}
			return manifest;
		}

		private void persistScormStructure(
				ScormContent content,
				ScormManifestMetadataDto manifest,
				String thumbnailUrl,
				String packageUrl,
				MultipartFile uploadFile,
				String sourceType,
				String notes
		) {
			recordPackageSnapshot(content, manifest, thumbnailUrl, packageUrl, uploadFile, sourceType, notes);
			if (manifest == null) {
				scormManifestRepository.deleteByScormContentId(content.getId());
				scormResourceRepository.deleteByScormContentId(content.getId());
				scormPackageFileRepository.deleteByScormContentId(content.getId());
				return;
			}

			scormManifestRepository.deleteByScormContentId(content.getId());
			scormResourceRepository.deleteByScormContentId(content.getId());

			ScormManifest manifestEntity = ScormManifest.builder()
					.scormContentId(content.getId())
					.identifier(manifest.identifier())
					.title(manifest.title())
					.description(manifest.description())
					.launchFile(manifest.launchFile())
					.scormVersion(manifest.scormVersion())
					.resourceCount(manifest.resourceCount())
					.rawManifestXml(manifest.rawManifestXml())
					.build();
			ScormManifest savedManifest = scormManifestRepository.save(manifestEntity);

			java.util.List<ScormResource> resources = new java.util.ArrayList<>();
			java.util.List<ScormManifestResourceDto> manifestResources = manifest.resources();
			if (manifestResources != null) {
				for (int i = 0; i < manifestResources.size(); i++) {
					ScormManifestResourceDto dto = manifestResources.get(i);
					boolean launchable = dto.href() != null && dto.href().equals(manifest.launchFile());
					resources.add(ScormResource.builder()
							.scormContentId(content.getId())
							.scormManifestId(savedManifest.getId())
							.resourceIdentifier(dto.identifier())
							.href(dto.href())
							.resourceType(dto.resourceType())
							.scormType(dto.scormType())
							.title(dto.title())
							.launchable(launchable)
							.orderIndex(i)
							.build());
				}
			}

			if (!resources.isEmpty()) {
				scormResourceRepository.saveAll(resources);
			}
		}

    private void ensureZipFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("A SCORM package ZIP file is required");
        }
        String mimeType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        boolean isZip = mimeType.contains("zip") || originalName.endsWith(".zip");
        if (!isZip) {
            throw new BadRequestException(
                    "Only ZIP files are accepted for SCORM package upload. Got: " +
                            (mimeType.isBlank() ? "unknown type" : mimeType)
            );
        }
    }

    private ScormContent findOrThrow(UUID id) {
        return scormContentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException(
                        "SCORM package not found with id: " + id
                ));
    }

	private CreateScormContentResponseDto processSingleBulkItem(CreateScormContentRequestDto dto) {
		log.info("Processing bulk upload item: {}", dto.title());

		CompletableFuture<String> thumbnailFuture = CompletableFuture.supplyAsync(
				() -> minioConfig.uploadImage(
						dto.thumbnail(),
						"scorm-content/thumbnails",
						"scorm_thumb",
						"Thumbnail"
				), fileUploadExecutor
		);
		CompletableFuture<String> packageFuture = CompletableFuture.supplyAsync(
				() -> uploadPackageFile(dto.uploadPackages(), UUID.randomUUID()),
				fileUploadExecutor
		);

		joinAndUnwrap(thumbnailFuture, packageFuture);

		String thumbnailUrl = thumbnailFuture.join();
		String packageUrl   = packageFuture.join();

		ScormContent saved = transactionTemplate.execute(status -> {
			ScormContent entity = scormContentMapper.toEntity(dto);
			entity.setThumbnail(thumbnailUrl);
			entity.setUploadPackages(packageUrl);
			entity.setSourceType("AUTHORED");
			entity.setStatus(ScormStatus.DRAFT);
			ScormManifestMetadataDto manifest = applyManifestMetadataIfZip(entity, dto.uploadPackages());

			ScormContent savedEntity = scormContentRepository.save(entity);
			persistScormStructure(savedEntity, manifest, thumbnailUrl, packageUrl, dto.uploadPackages(), "BULK", null);
			return savedEntity;
		});

		log.info("Bulk item saved with id: {}", saved.getId());
		return resolvePackageUrl(scormContentMapper.toDto(saved));
	}

    private String uploadPackageFile(MultipartFile file, UUID referenceId) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Package file cannot be empty");
        }

        String mimeType = file.getContentType() != null
                ? file.getContentType().toLowerCase()
                : "";
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        boolean isZip = mimeType.contains("zip") || originalName.endsWith(".zip");

        log.info("Uploading package file with MIME type: {}", mimeType);

        if (isZip) {
            scormZipValidator.ensureValid(file);
            return minioConfig.uploadArchive(
                    file, "scorm-content/packages/scorm-zips", "scorm_zip_" + referenceId
            );
        }
        if (MinioConfig.ALLOWED_VIDEO_TYPES.contains(mimeType)) {
            return minioConfig.uploadVideo(
                    file, "scorm-content/packages/videos", "scorm_video_" + referenceId
            );
        }
        if (MinioConfig.ALLOWED_DOCUMENT_TYPES.contains(mimeType)) {
            return minioConfig.uploadDocument(
                    file, "scorm-content/packages/documents", "scorm_doc_" + referenceId
            );
        }

        List<String> audioTypes = List.of(
                "audio/mpeg", "audio/mp3", "audio/wav",
                "audio/ogg", "audio/aac", "audio/x-wav"
        );
        if (audioTypes.contains(mimeType)) {
            return minioConfig.uploadDocument(
                    file, "scorm-content/packages/audio", "scorm_audio_" + referenceId
            );
        }

        throw new BadRequestException(
                "Unsupported file type: " + mimeType +
                        ". Allowed: ZIP, PDF, Excel, Word, MP4, MPEG, MOV, WEBM, MP3, WAV, OGG, AAC"
        );
    }

		private void recordPackageSnapshot(
				ScormContent content,
				ScormManifestMetadataDto manifest,
				String thumbnailUrl,
				String packageUrl,
				MultipartFile uploadFile,
				String sourceType,
				String notes
		) {
			int nextVersion = scormPackageVersionRepository.findTopByScormContentIdOrderByVersionNumberDesc(content.getId())
					.map(version -> version.getVersionNumber() + 1)
					.orElse(1);

			ScormPackageVersion version = ScormPackageVersion.builder()
					.scormContentId(content.getId())
					.versionNumber(nextVersion)
					.sourceType(sourceType)
					.packageUrl(packageUrl)
					.thumbnailUrl(thumbnailUrl)
					.manifestIdentifier(manifest != null ? manifest.identifier() : content.getManifestIdentifier())
					.launchFile(manifest != null ? manifest.launchFile() : content.getLaunchFile())
					.scormVersion(manifest != null ? manifest.scormVersion() : content.getScormVersion())
					.status(content.getStatus())
					.notes(notes)
					.build();

			scormPackageVersionRepository.save(version);

			if (uploadFile != null && !uploadFile.isEmpty()) {
				String fileName = uploadFile.getOriginalFilename() != null ? uploadFile.getOriginalFilename() : "scorm-package";
				ScormPackageFile packageFile = ScormPackageFile.builder()
						.scormContentId(content.getId())
						.versionNumber(nextVersion)
						.sourceType(sourceType)
						.fileName(fileName)
						.contentType(uploadFile.getContentType())
						.fileSizeBytes(uploadFile.getSize())
						.fileUrl(packageUrl)
						.originalArchive(fileName.toLowerCase().endsWith(".zip"))
						.build();
				scormPackageFileRepository.save(packageFile);
			}
		}

		private String resolveText(String preferred, String secondary, String tertiary, String fallback) {
			if (preferred != null && !preferred.isBlank()) {
				return preferred;
			}
			if (secondary != null && !secondary.isBlank()) {
				return secondary;
			}
			if (tertiary != null && !tertiary.isBlank()) {
				return tertiary;
			}
			return fallback;
		}

		private String fallbackFileName(MultipartFile file) {
			String original = file != null && file.getOriginalFilename() != null ? file.getOriginalFilename() : "scorm-package";
			int dot = original.lastIndexOf('.');
			return dot > 0 ? original.substring(0, dot) : original;
		}

		private String resolveThumbnailUrl(MultipartFile thumbnail, String packageTitle) {
			if (thumbnail != null && !thumbnail.isEmpty()) {
				return minioConfig.uploadImage(
						thumbnail,
						"scorm-content/thumbnails",
						"scorm_thumb",
						"Thumbnail"
				);
			}

			String safeTitle = packageTitle != null && !packageTitle.isBlank() ? packageTitle : "SCORM Package";
			return "https://placehold.co/1200x630/png?text=" + safeTitle.replace(" ", "+");
		}

		private void joinAndUnwrap(CompletableFuture<?>... futures) {
			try {
				CompletableFuture.allOf(futures).join();
			} catch (Exception e) {
				Throwable cause = e.getCause() != null ? e.getCause() : e;
				if (cause instanceof BadRequestException ex) {
					throw ex;
				}
				throw new BadRequestException("File upload failed: " + cause.getMessage());
			}
		}

	private ScormManifestResponseDto tryGetManifest(UUID id) {
		try {
			return getScormManifest(id);
		} catch (NotFoundException ex) {
			return null;
		}
	}

	private ScormViewerPageBuilder.ContentKind resolveContentKind(ScormContent content) {
		String url = content.getUploadPackages() != null ? content.getUploadPackages().toLowerCase() : "";
		if (url.endsWith(".mp4") || url.endsWith(".webm") || url.endsWith(".mov")) return ScormViewerPageBuilder.ContentKind.VIDEO;
		if (url.endsWith(".pdf")) return ScormViewerPageBuilder.ContentKind.PDF;
		if (url.endsWith(".mp3") || url.endsWith(".wav") || url.endsWith(".ogg") || url.endsWith(".aac")) return ScormViewerPageBuilder.ContentKind.AUDIO;
		if (url.endsWith(".doc") || url.endsWith(".docx") || url.endsWith(".xls") || url.endsWith(".xlsx")) return ScormViewerPageBuilder.ContentKind.DOCUMENT;
		return ScormViewerPageBuilder.ContentKind.UNKNOWN;
	}

	private String fileExtensionFromUrl(String url) {
		if (url == null) return "";
		String clean = url.split("\\?")[0];
		int dot = clean.lastIndexOf('.');
		return dot > 0 ? clean.substring(dot) : "";
	}

	private String resolveOriginalFileName(UUID id, ScormContent content) {
		return scormPackageFileRepository.findByScormContentIdOrderByVersionNumberDesc(id)
				.stream()
				.findFirst()
				.map(ScormPackageFile::getFileName)
				.orElseGet(() -> "content" + fileExtensionFromUrl(content.getUploadPackages()));
	}

    private String buildAbsoluteUrl(UUID id, String suffix) {
        return publicBaseUrl + "/api/v1/scorm-content/" + id + "/" + suffix;
    }

	private CreateScormContentResponseDto resolvePackageUrl(CreateScormContentResponseDto dto) {
		String packageUrl = (dto.uploadPackages() != null && !dto.uploadPackages().isBlank())
				? minioConfig.getPresignedUrl(dto.uploadPackages(), 120)
				: null;

		return new CreateScormContentResponseDto(
				dto.id(), dto.title(), dto.description(), dto.packageVersion(),
				dto.scormVersion(), dto.category(), dto.difficulty(), dto.estimatedDuration(),
				dto.tags(), packageUrl, dto.sourceType(), dto.draftId(),
				dto.manifestIdentifier(), dto.launchFile(), dto.resourceCount(),
				dto.authorName(), dto.organization(), dto.language(), dto.keywords(),
				dto.thumbnail(),
				dto.visibility(), dto.status(), dto.createdAt(), dto.updatedAt()
		);
	}

    private ScormPackageVersionResponseDto resolveVersionUrls(ScormPackageVersionResponseDto dto) {
        String packageUrl = (dto.packageUrl() != null && !dto.packageUrl().isBlank())
                ? minioConfig.getPresignedUrl(dto.packageUrl(), 120)
                : null;

        return new ScormPackageVersionResponseDto(
                dto.id(), dto.scormContentId(), dto.versionNumber(), dto.sourceType(),
                packageUrl,
                dto.thumbnailUrl(),
                dto.manifestIdentifier(), dto.launchFile(), dto.scormVersion(),
                dto.status(), dto.notes(), dto.createdAt(), dto.updatedAt()
        );
    }

    private ScormPackageFileResponseDto resolveFileUrl(ScormPackageFileResponseDto dto) {
        String fileUrl = (dto.fileUrl() != null && !dto.fileUrl().isBlank())
                ? minioConfig.getPresignedUrl(dto.fileUrl(), 120)
                : null;

        return new ScormPackageFileResponseDto(
                dto.id(), dto.scormContentId(), dto.versionNumber(), dto.sourceType(),
                dto.fileName(), dto.contentType(), dto.fileSizeBytes(),
                fileUrl,
                dto.originalArchive(), dto.createdAt(), dto.updatedAt()
        );
    }
}
