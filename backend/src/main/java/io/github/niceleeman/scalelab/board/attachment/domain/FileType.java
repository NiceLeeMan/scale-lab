package io.github.niceleeman.scalelab.board.attachment.domain;

import java.util.Set;

public enum FileType {

    IMAGE(Set.of("jpg", "jpeg", "png", "webp", "gif")),
    DOCUMENT(Set.of("pdf", "txt", "docx", "xlsx", "pptx", "hwp", "hwpx"));

    private final Set<String> extensions;

    FileType(Set<String> extensions){
        this.extensions = extensions;
    }

    public boolean supportsExtension(String extension){
        return extensions.contains(extension);
    }
}