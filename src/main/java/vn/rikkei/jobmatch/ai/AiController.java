package vn.rikkei.jobmatch.ai;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {
    private final AiMatchService service;

    public AiController(AiMatchService service) { this.service = service; }

    @PostMapping("/match")
    public MatchResponse match(@Valid @RequestBody MatchRequest request) {
        return service.match(request);
    }
}
