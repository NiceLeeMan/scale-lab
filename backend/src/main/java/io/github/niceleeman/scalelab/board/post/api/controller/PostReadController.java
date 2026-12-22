package io.github.niceleeman.scalelab.board.post.api.controller;


import io.github.niceleeman.scalelab.board.post.api.dto.PostListResponse;
import io.github.niceleeman.scalelab.board.post.application.PostReadService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/posts")
public class PostReadController {

    private final PostReadService postReadService;

    public PostReadController(PostReadService postReadService) {
        this.postReadService = postReadService;
    }


    @GetMapping
    public ResponseEntity<PostListResponse> getPostList(
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "sort", required = false) String sort
    ) {
        Integer pageNumber = page == null ? null : Integer.valueOf(page);
        PostListResponse response = postReadService.getPostList(pageNumber, sort);
        return ResponseEntity.ok(response);
    }


}
