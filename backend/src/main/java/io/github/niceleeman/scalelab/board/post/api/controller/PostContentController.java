package io.github.niceleeman.scalelab.board.post.api.controller;


import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateRequest;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateResponse;
import io.github.niceleeman.scalelab.board.post.application.PostContentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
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


}
