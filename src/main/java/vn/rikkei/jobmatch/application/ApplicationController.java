package vn.rikkei.jobmatch.application;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PatchMapping("/api/applications/{id}/status")
    public ApplicationResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        return applicationService.changeStatus(id, request);
    }

    @GetMapping("/api/jobs/{jobId}/applications")
    public List<ApplicationResponse> list(@PathVariable Long jobId, @RequestParam(required = false) String status) {
        return applicationService.list(jobId, status);
    }

    @PostMapping("/api/jobs/{jobId}/applications")
    public ResponseEntity<ApplicationResponse> apply(@PathVariable Long jobId, @Valid @RequestBody ApplyRequest req) {
        ApplicationResponse res = applicationService.apply(jobId, req);
        return ResponseEntity.created(URI.create("/api/applications/" + res.id())).body(res);
    }
}
