package io.github.niceleeman.scalelab.board.post.domain;

import io.github.niceleeman.scalelab.global.exception.BusinessException;

/**
 * 게시글 도메인 오류임을 타입으로 드러내고, 게시글 오류 코드만 전달할 수 있게 한다.
 * HTTP 오류 응답은 BusinessException과 동일하게 공통 예외 핸들러가 처리한다.
 */
public class PostException extends BusinessException {

    public PostException(PostErrorCode errorCode) {
        super(errorCode);
    }
}
