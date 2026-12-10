package io.github.niceleeman.scalelab.board.post.infra.persist.repository;

import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;


@Repository
public interface postContentRepository extends JpaRepository<Post,Long> {

}
