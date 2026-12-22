package io.github.niceleeman.scalelab.board.post.application;

import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PostViewCounter {

    private final PostContentRepository postContentRepository;

    public PostViewCounter(PostContentRepository postContentRepository) {
        this.postContentRepository = postContentRepository;
    }

    @Transactional
    public void recordPostView(Long postId) {
        postContentRepository.incrementViewCount(postId);
    }
}
