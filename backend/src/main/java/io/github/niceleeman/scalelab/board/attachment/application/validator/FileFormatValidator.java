package io.github.niceleeman.scalelab.board.attachment.application.validator;

import java.io.InputStream;

public interface FileFormatValidator {

    boolean supports(String extension);

    // 입력 스트림은 호출자가 닫는다.
    void validate(InputStream inputStream, String declaredContentType);

}
