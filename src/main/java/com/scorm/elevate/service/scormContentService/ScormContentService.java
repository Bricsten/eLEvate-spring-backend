package com.scorm.elevate.service.scormContentService;
import com.scorm.elevate.config.cloudinaryConfig.CloudinaryConfig;
import com.scorm.elevate.dtos.scormContent.*;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.enums.*;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.mappers.scormContentMapper.ScormContentMapper;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import com.scorm.elevate.utils.scormContentSpecification.ScormContentSpecification;
import com.scorm.elevate.utils.scormPackageBuilder.ScormPackageBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
@Slf4j
public class ScormContentService {

		private final ScormContentRepository scormContentRepository;
		private final ScormContentMapper scormContentMapper;
		private final CloudinaryConfig cloudinaryConfig;
		private final Executor fileUploadExecutor;
		private final ScormPackageBuilder scormPackageBuilder;
		
		public ScormContentService(
				ScormContentRepository scormContentRepository,
				ScormContentMapper scormContentMapper,
				CloudinaryConfig cloudinaryConfig,
				ScormPackageBuilder scormPackageBuilder,
				@Qualifier("fileUploadExecutor") Executor fileUploadExecutor
		) {
			this.scormContentRepository = scormContentRepository;
			this.scormContentMapper     = scormContentMapper;
			this.cloudinaryConfig       = cloudinaryConfig;
			this.scormPackageBuilder    = scormPackageBuilder;
			this.fileUploadExecutor     = fileUploadExecutor;
		}
		
		@Transactional
		public CreateScormContentResponseDto createScormPackage(
				CreateScormContentRequestDto requestDto
		) {
			log.info("Creating SCORM package: {}", requestDto.title());
			
			CompletableFuture<String> thumbnailFuture = CompletableFuture.supplyAsync(
					() -> cloudinaryConfig.uploadImage(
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
			entity.setStatus(ScormStatus.PUBLISHED);
			
			ScormContent saved = scormContentRepository.save(entity);
			log.info("SCORM package created with id: {}", saved.getId());
			
			return scormContentMapper.toDto(saved);
		}
		
		@Transactional(readOnly = true)
		public List<CreateScormContentResponseDto> getAllScormPackages() {
			log.info("Fetching all SCORM packages");
			return scormContentRepository.findAll()
					       .stream()
					       .map(scormContentMapper::toDto)
					       .toList();
		}
		
		@Transactional(readOnly = true)
		public CreateScormContentResponseDto getScormPackageById(UUID id) {
			log.info("Fetching SCORM package with id: {}", id);
			return scormContentMapper.toDto(findOrThrow(id));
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
				String oldPackage   = entity.getUploadPackages();
				
				CompletableFuture<String> thumbnailFuture = CompletableFuture.supplyAsync(
						() -> {
							cloudinaryConfig.deleteByUrl(oldThumbnail);
							return cloudinaryConfig.uploadImage(
									requestDto.thumbnail(),
									"scorm-content/thumbnails",
									"scorm_thumb",
									"Thumbnail"
							);
						}, fileUploadExecutor
				);
				
				CompletableFuture<String> packageFuture = CompletableFuture.supplyAsync(
						() -> {
							cloudinaryConfig.deleteByUrl(oldPackage);
							return uploadPackageFile(requestDto.uploadPackages(), id);
						}, fileUploadExecutor
				);
				
				joinAndUnwrap(thumbnailFuture, packageFuture);
				entity.setThumbnail(thumbnailFuture.join());
				entity.setUploadPackages(packageFuture.join());
				
			} else {
				if (hasThumbnail) {
					cloudinaryConfig.deleteByUrl(entity.getThumbnail());
					entity.setThumbnail(cloudinaryConfig.uploadImage(
							requestDto.thumbnail(),
							"scorm-content/thumbnails",
							"scorm_thumb",
							"Thumbnail"
					));
				}
				if (hasPackage) {
					cloudinaryConfig.deleteByUrl(entity.getUploadPackages());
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
			if (requestDto.status() != null)            entity.setStatus(requestDto.status());
			
			ScormContent updated = scormContentRepository.save(entity);
			log.info("SCORM package updated: {}", updated.getId());
			
			return scormContentMapper.toDto(updated);
		}
		
		@Transactional
		public void deleteScormPackage(UUID id) {
			log.info("Deleting SCORM package with id: {}", id);
			ScormContent entity = findOrThrow(id);
			
			String thumbnailUrl = entity.getThumbnail();
			String packageUrl   = entity.getUploadPackages();
			
			CompletableFuture<Void> deleteThumbnail = CompletableFuture.runAsync(
					() -> cloudinaryConfig.deleteByUrl(thumbnailUrl), fileUploadExecutor
			);
			CompletableFuture<Void> deletePackage = CompletableFuture.runAsync(
					() -> cloudinaryConfig.deleteByUrl(packageUrl), fileUploadExecutor
			);
			
			CompletableFuture.allOf(deleteThumbnail, deletePackage).join();
			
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
					filterDto.status()
			);
			
			Page<ScormContent> page = scormContentRepository.findAll(spec, pageable);
			
			List<CreateScormContentResponseDto> content = page.getContent()
					                                              .stream()
					                                              .map(scormContentMapper::toDto)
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

		@Transactional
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
			
			if (thumbnails.size() != count    ||
					    requestDto.titles().size() != count ||
					    requestDto.authorNames().size() != count) {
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
						thumbnails.get(i)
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
		
		private ScormContent findOrThrow(UUID id) {
			return scormContentRepository.findById(id)
					       .orElseThrow(() -> new NotFoundException(
							       "SCORM package not found with id: " + id
					       ));
		}
		
		private CreateScormContentResponseDto processSingleBulkItem(CreateScormContentRequestDto dto) {
			log.info("Processing bulk upload item: {}", dto.title());
			
			CompletableFuture<String> thumbnailFuture = CompletableFuture.supplyAsync(
					() -> cloudinaryConfig.uploadImage(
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
			
			ScormContent entity = scormContentMapper.toEntity(dto);
			entity.setThumbnail(thumbnailFuture.join());
			entity.setUploadPackages(packageFuture.join());
			entity.setStatus(ScormStatus.DRAFT);
			
			ScormContent saved = scormContentRepository.save(entity);
			log.info("Bulk item saved with id: {}", saved.getId());
			
			return scormContentMapper.toDto(saved);
		}
		
		private String uploadPackageFile(MultipartFile file, UUID referenceId) {
			if (file == null || file.isEmpty()) {
				throw new BadRequestException("Package file cannot be empty");
			}
			
			String mimeType = file.getContentType() != null
					                  ? file.getContentType().toLowerCase()
					                  : "";
			
			log.info("Uploading package file with MIME type: {}", mimeType);
			
			if (CloudinaryConfig.ALLOWED_VIDEO_TYPES.contains(mimeType)) {
				return cloudinaryConfig.uploadVideo(
						file, "scorm-content/packages/videos", "scorm_video_" + referenceId
				);
			}
			if (CloudinaryConfig.ALLOWED_DOCUMENT_TYPES.contains(mimeType)) {
				return cloudinaryConfig.uploadDocument(
						file, "scorm-content/packages/documents", "scorm_doc_" + referenceId
				);
			}
			
			List<String> audioTypes = List.of(
					"audio/mpeg", "audio/mp3", "audio/wav",
					"audio/ogg", "audio/aac", "audio/x-wav"
			);
			if (audioTypes.contains(mimeType)) {
				return cloudinaryConfig.uploadDocument(
						file, "scorm-content/packages/audio", "scorm_audio_" + referenceId
				);
			}
			
			throw new BadRequestException(
					"Unsupported file type: " + mimeType +
							". Allowed: PDF, Excel, Word, MP4, MPEG, MOV, WEBM, MP3, WAV, OGG, AAC"
			);
		}

		public byte[] downloadScormPackage(UUID id) {
			log.info("Building SCORM ZIP for package id: {}", id);
			ScormContent content = findOrThrow(id);
			return scormPackageBuilder.buildScormZip(content);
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
}
