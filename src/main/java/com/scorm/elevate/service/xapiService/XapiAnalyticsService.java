package com.scorm.elevate.service.xapiService;

import com.scorm.elevate.dtos.lrsConfiguration.XapiAnalyticsSummaryDto;
import com.scorm.elevate.dtos.xapiAnalytics.LessonFunnelDto;
import com.scorm.elevate.dtos.xapiAnalytics.PackageQualityDto;
import com.scorm.elevate.dtos.xapiAnalytics.PackageQualitySummaryDto;
import com.scorm.elevate.dtos.xapiAnalytics.QuestionStatDto;
import com.scorm.elevate.dtos.xapiAnalytics.QuizStatDto;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.entity.xapiStatement.XapiStatement;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import com.scorm.elevate.repository.xapiStatementRepository.XapiStatementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class XapiAnalyticsService {

    private final XapiStatementRepository xapiStatementRepository;
    private final ScormRegistrationRepository scormRegistrationRepository;
    private final ScormContentRepository scormContentRepository;

    @Transactional(readOnly = true)
    public XapiAnalyticsSummaryDto getSummary() {
        return new XapiAnalyticsSummaryDto(
                xapiStatementRepository.count(),
                xapiStatementRepository.countByLrsDeliveryStatus("pending"),
                xapiStatementRepository.countByLrsDeliveryStatus("delivered"),
                xapiStatementRepository.countByLrsDeliveryStatus("failed"),
                scormRegistrationRepository.count(),
                xapiStatementRepository.countDistinctScormContentId()
        );
    }

    /**
     * Package-quality report from the xAPI statements a package emits: completion/pass rate,
     * where learners drop off (lesson funnel), and per-question correct % (worst first).
     */
    @Transactional(readOnly = true)
    public PackageQualityDto getPackageQuality(UUID scormContentId) {
        return aggregate(scormContentId, xapiStatementRepository.findByScormContentIdOrderByRecordedAtAsc(scormContentId));
    }

    /**
     * Cross-package overview — one row per package that has xAPI data, weakest first,
     * so the author can see at a glance which packages need fixing and why.
     */
    @Transactional(readOnly = true)
    public List<PackageQualitySummaryDto> getPackagesQuality() {
        Map<UUID, List<XapiStatement>> byPackage = xapiStatementRepository.findAll().stream()
                .filter(s -> s.getScormContentId() != null)
                .collect(Collectors.groupingBy(XapiStatement::getScormContentId));

        return byPackage.entrySet().stream()
                .map(entry -> toSummary(aggregate(entry.getKey(), entry.getValue())))
                .sorted(Comparator.comparingInt(PackageQualitySummaryDto::completionRate)
                        .thenComparing(Comparator.comparingLong(PackageQualitySummaryDto::learners).reversed()))
                .collect(Collectors.toList());
    }

    private PackageQualitySummaryDto toSummary(PackageQualityDto quality) {
        String title = scormContentRepository.findById(quality.scormContentId())
                .map(ScormContent::getTitle)
                .orElse("Unknown package");

        QuestionStatDto worst = quality.questions().isEmpty() ? null : quality.questions().get(0);

        // Biggest fall-off between two consecutive lessons = where the content loses people.
        String dropLesson = null;
        Integer dropPercent = null;
        List<LessonFunnelDto> funnel = quality.lessonFunnel();
        long biggestDrop = 0;
        for (int i = 1; i < funnel.size(); i++) {
            long drop = funnel.get(i - 1).reached() - funnel.get(i).reached();
            if (drop > biggestDrop) {
                biggestDrop = drop;
                dropLesson = funnel.get(i - 1).lessonName();
                dropPercent = quality.learners() > 0 ? (int) Math.round(drop * 100.0 / quality.learners()) : 0;
            }
        }

        return new PackageQualitySummaryDto(
                quality.scormContentId(), title, quality.learners(), quality.completions(), quality.completionRate(),
                quality.passes(), quality.passRate(), quality.averageScore(), quality.questions().size(),
                worst != null ? worst.questionName() : null,
                worst != null ? worst.correctPercent() : null,
                dropLesson, dropPercent);
    }

    private PackageQualityDto aggregate(UUID scormContentId, List<XapiStatement> statements) {

        Set<UUID> learners = new HashSet<>();
        Set<UUID> completions = new HashSet<>();
        Set<UUID> passes = new HashSet<>();
        List<Double> completionScores = new ArrayList<>();

        Map<String, Set<UUID>> lessonReach = new LinkedHashMap<>();
        Map<String, String> lessonName = new LinkedHashMap<>();

        Map<String, long[]> questionCounts = new LinkedHashMap<>(); // [total, correct]
        Map<String, String> questionName = new LinkedHashMap<>();

        Map<String, long[]> quizCounts = new LinkedHashMap<>(); // [attempts, passes, fails]
        Map<String, String> quizName = new LinkedHashMap<>();

        for (XapiStatement s : statements) {
            String verb = s.getVerb() != null ? s.getVerb() : "";
            UUID reg = s.getRegistrationId();
            // Course-level statements carry no object id; per-lesson / per-quiz statements do.
            // Gating on this keeps item-level completed/passed from inflating course rates.
            String obj = s.getObjectId();

            if (verb.endsWith("launched") || verb.endsWith("initialized")) {
                if (reg != null) learners.add(reg);
            } else if (verb.endsWith("completed") && obj == null) {
                if (reg != null) {
                    completions.add(reg);
                    if (Boolean.TRUE.equals(s.getSuccess())) passes.add(reg);
                }
                if (s.getScoreScaled() != null) completionScores.add(s.getScoreScaled());
            } else if (verb.endsWith("passed") && obj == null) {
                if (reg != null) passes.add(reg);
            } else if ((verb.endsWith("progressed") || verb.endsWith("experienced") || verb.endsWith("completed"))
                    && obj != null) {
                // Lesson-level reach: a lesson viewed, progressed through, or finished.
                if (reg != null) {
                    lessonReach.computeIfAbsent(obj, k -> new HashSet<>()).add(reg);
                    if (s.getObjectName() != null) lessonName.putIfAbsent(obj, s.getObjectName());
                }
            } else if (verb.endsWith("answered") && obj != null) {
                long[] c = questionCounts.computeIfAbsent(obj, k -> new long[2]);
                c[0]++;
                if (Boolean.TRUE.equals(s.getSuccess())) c[1]++;
                if (s.getObjectName() != null) questionName.putIfAbsent(obj, s.getObjectName());
            } else if (verb.endsWith("attempted") && obj != null) {
                quizCounts.computeIfAbsent(obj, k -> new long[3])[0]++;
                if (s.getObjectName() != null) quizName.putIfAbsent(obj, s.getObjectName());
            } else if ((verb.endsWith("passed") || verb.endsWith("failed")) && obj != null) {
                // Quiz-level outcome (course-level passed/failed carry no object id and are handled above).
                long[] c = quizCounts.computeIfAbsent(obj, k -> new long[3]);
                if (verb.endsWith("passed")) c[1]++; else c[2]++;
                if (s.getObjectName() != null) quizName.putIfAbsent(obj, s.getObjectName());
            }
        }

        long learnerCount = learners.size();
        long completionCount = completions.size();
        long passCount = passes.size();
        int completionRate = learnerCount > 0 ? (int) Math.round(completionCount * 100.0 / learnerCount) : 0;
        int passRate = completionCount > 0 ? (int) Math.round(passCount * 100.0 / completionCount) : 0;
        Integer averageScore = completionScores.isEmpty()
                ? null
                : (int) Math.round(completionScores.stream().mapToDouble(Double::doubleValue).average().orElse(0) * 100);

        List<LessonFunnelDto> lessonFunnel = lessonReach.entrySet().stream()
                .map(e -> new LessonFunnelDto(
                        e.getKey(),
                        lessonName.getOrDefault(e.getKey(), e.getKey()),
                        e.getValue().size(),
                        learnerCount > 0 ? (int) Math.round(e.getValue().size() * 100.0 / learnerCount) : 0))
                .sorted(Comparator.comparingInt(l -> lessonSortKey(l.lessonId())))
                .collect(Collectors.toList());

        List<QuestionStatDto> questions = questionCounts.entrySet().stream()
                .map(e -> {
                    long total = e.getValue()[0];
                    long correct = e.getValue()[1];
                    int pct = total > 0 ? (int) Math.round(correct * 100.0 / total) : 0;
                    return new QuestionStatDto(e.getKey(), questionName.getOrDefault(e.getKey(), e.getKey()), total, correct, pct);
                })
                .sorted(Comparator.comparingInt(QuestionStatDto::correctPercent))
                .collect(Collectors.toList());

        List<QuizStatDto> quizzes = quizCounts.entrySet().stream()
                .map(e -> {
                    long attempts = e.getValue()[0];
                    long quizPasses = e.getValue()[1];
                    long quizFails = e.getValue()[2];
                    long submissions = quizPasses + quizFails;
                    int pct = submissions > 0 ? (int) Math.round(quizPasses * 100.0 / submissions) : 0;
                    return new QuizStatDto(e.getKey(), quizName.getOrDefault(e.getKey(), e.getKey()),
                            attempts, quizPasses, quizFails, pct);
                })
                .sorted(Comparator.comparingInt(q -> lessonSortKey(q.quizId())))
                .collect(Collectors.toList());

        return new PackageQualityDto(
                scormContentId, learnerCount, completionCount, completionRate,
                passCount, passRate, averageScore, lessonFunnel, questions, quizzes);
    }

    private int lessonSortKey(String lessonId) {
        try {
            int dash = lessonId.lastIndexOf('-');
            return dash >= 0 ? Integer.parseInt(lessonId.substring(dash + 1)) : 0;
        } catch (Exception e) {
            return 0;
        }
    }
}
