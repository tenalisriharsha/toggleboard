package com.toggleboard.api.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record UpdateFlagRequest(
        @NotBlank String name,
        String description,
        @NotNull Boolean enabled,
        @NotNull @Min(0) @Max(100) Integer rolloutPercentage,
        @Valid List<VariantDto> variants,
        String defaultVariantKey,
        @Valid List<TargetingRuleDto> targetingRules,
        List<String> segmentKeys
) {
}
