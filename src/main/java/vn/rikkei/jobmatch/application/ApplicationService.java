package vn.rikkei.jobmatch.application;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import vn.rikkei.jobmatch.common.BadRequestException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.common.BusinessException;
import vn.rikkei.jobmatch.common.ResourceNotFoundException;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@Service
@Transactional
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final JobRepository jobRepository;

    public ApplicationService(ApplicationRepository applicationRepository, JobRepository jobRepository) {
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
    }

    public ApplicationResponse apply(Long jobId, ApplyRequest req) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin tuyển dụng id=" + jobId));
        if (!"OPEN".equals(job.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "JOB_CLOSED", "Tin tuyển dụng đã đóng");
        }
        String email = req.candidateEmail().trim().toLowerCase(Locale.ROOT);
        if (applicationRepository.existsByJobIdAndCandidateEmailIgnoreCase(jobId, email)) {
            throw new BusinessException(HttpStatus.CONFLICT, "ALREADY_APPLIED", "Ứng viên đã nộp hồ sơ cho tin này");
        }
        JobApplication a = new JobApplication();
        a.setJob(job);
        a.setCandidateEmail(email);
        a.setStatus("SUBMITTED");
        a.setAppliedAt(LocalDateTime.now().withNano(0));
        return ApplicationResponse.from(applicationRepository.save(a));
    }

    public ApplicationResponse changeStatus(Long id, StatusRequest request) {
        JobApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ id=" + id));
        String next = request.status();
        boolean allowed = switch (application.getStatus()) {
            case "SUBMITTED" -> Set.of("REVIEWING", "REJECTED").contains(next);
            case "REVIEWING" -> Set.of("REJECTED", "HIRED").contains(next);
            default -> false;
        };
        if (!allowed) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_TRANSITION", "Không được chuyển trạng thái này");
        }
        application.setStatus(next);
        if ("HIRED".equals(next)) application.getJob().setStatus("CLOSED");
        return ApplicationResponse.from(application);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> list(Long jobId, String status) {
        if (status != null && !Set.of("SUBMITTED", "REVIEWING", "REJECTED", "HIRED").contains(status)) {
            throw new BadRequestException("Trạng thái không hợp lệ");
        }
        if (!jobRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("Không tìm thấy tin tuyển dụng id=" + jobId);
        }
        return applicationRepository.findByJobIdOrderByAppliedAtAscIdAsc(jobId).stream()
                .filter(a -> status == null || status.equals(a.getStatus()))
                .map(ApplicationResponse::from).toList();
    }
}
