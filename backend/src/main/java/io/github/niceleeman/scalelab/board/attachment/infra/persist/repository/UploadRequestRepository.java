package io.github.niceleeman.scalelab.board.attachment.infra.persist.repository;

import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;


@Repository
public interface UploadRequestRepository extends JpaRepository<UploadRequest,Long> {

    @Modifying
    @Query("UPDATE UploadRequest u SET u.userId = NULL WHERE u.userId = :userId")
    void detachUser(@Param("userId") Long userId);
}
