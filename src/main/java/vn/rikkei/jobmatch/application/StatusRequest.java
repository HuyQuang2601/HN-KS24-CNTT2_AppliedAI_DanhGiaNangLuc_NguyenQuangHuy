package vn.rikkei.jobmatch.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record StatusRequest(
        @NotBlank(message = "status là bắt buộc")
        @Pattern(regexp = "SUBMITTED|REVIEWING|REJECTED|HIRED", message = "Trạng thái không hợp lệ")
        String status) {
}
