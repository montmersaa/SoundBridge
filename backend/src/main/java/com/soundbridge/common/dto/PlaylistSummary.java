package com.soundbridge.common.dto;

public record PlaylistSummary(
        String id,
        String name,
        String description,
        int trackCount,
        String imageUrl) {
}
