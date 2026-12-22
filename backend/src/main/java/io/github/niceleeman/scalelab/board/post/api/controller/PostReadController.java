package io.github.niceleeman.scalelab.board.post.api.controller;


import io.github.niceleeman.scalelab.board.post.api.dto.PostDetailResponse;
import io.github.niceleeman.scalelab.board.post.api.dto.PostListResponse;
import io.github.niceleeman.scalelab.board.post.application.PostReadService;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.NoSuchElementException;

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

    @GetMapping("/{postId}")
    public ResponseEntity<PostDetailResponse> getPostDetail(
            @PathVariable("postId") Long postId,
            Principal principal
    ) {
        Long userId = principal == null ? null : Long.valueOf(principal.getName());
        try {
            PostDetailResponse response = postReadService.getDetails(postId, userId);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
        }
    }

}
