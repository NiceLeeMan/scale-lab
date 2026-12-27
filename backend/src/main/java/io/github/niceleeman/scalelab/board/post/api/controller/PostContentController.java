package io.github.niceleeman.scalelab.board.post.api.controller;


import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateRequest;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateResponse;
import io.github.niceleeman.scalelab.board.post.api.dto.PostDeleteResponse;
import io.github.niceleeman.scalelab.board.post.api.dto.PostUpdateRequest;
import io.github.niceleeman.scalelab.board.post.api.dto.PostUpdateResponse;
import io.github.niceleeman.scalelab.board.post.application.PostContentService;
import io.github.niceleeman.scalelab.global.exception.RequestAuthenticationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/post")
public class PostContentController {

    private final PostContentService postContentService;

    public PostContentController(PostContentService postContentService) {
        this.postContentService = postContentService;
    }


    @PostMapping("/create")
    public ResponseEntity<PostCreateResponse> createPost(@Valid @RequestBody PostCreateRequest request,
                                                         Principal principal){
        Long userId = Long.valueOf(principal.getName());
        String nickname = "HEELO"; //Principal에서 닉네임 추출

        PostCreateResponse response = postContentService.createPost(userId,nickname,request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @PutMapping("/{postId}")
    public ResponseEntity<PostUpdateResponse> updatePost(
            @PathVariable("postId") @Positive Long postId,
            @Valid @RequestBody PostUpdateRequest request,
            Principal principal
    ) {
        if (principal == null) {
            throw RequestAuthenticationException.required();
        }

        Long requesterId = Long.valueOf(principal.getName());
        Long updatedPostId = postContentService.updatePost(postId, requesterId, request);
        return ResponseEntity.ok(new PostUpdateResponse(updatedPostId.toString()));
    }

    @DeleteMapping("/{postId}")
    public ResponseEntity<PostDeleteResponse> deletePost(@PathVariable("postId") @Positive Long postId,
                                                         Principal principal) {
        // TODO: JWT 인증 모듈이 무인증 요청에 401을 반환하면 이 검사를 제거한다.
        if (principal == null) {
            throw RequestAuthenticationException.required();
        }

        Long userId = Long.valueOf(principal.getName());
        Long deletedPostId = postContentService.deletePost(postId, userId);
        return ResponseEntity.ok(new PostDeleteResponse(deletedPostId.toString()));
    }

}
