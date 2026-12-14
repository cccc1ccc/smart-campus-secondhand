package com.must.secondhand.repository;

import com.must.secondhand.model.entity.ModerationAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {

    Page<ModerationAction> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<ModerationAction> findTop50ByOrderByCreatedAtDesc();
}
