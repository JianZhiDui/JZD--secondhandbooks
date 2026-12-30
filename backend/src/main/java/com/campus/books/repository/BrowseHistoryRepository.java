package com.campus.books.repository;

import com.campus.books.entity.BrowseHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BrowseHistoryRepository extends JpaRepository<BrowseHistory, Long> {
    List<BrowseHistory> findTop50ByUserIdOrderByViewedAtDescIdDesc(Long userId);
    Optional<BrowseHistory> findByUserIdAndBookId(Long userId, Long bookId);
}
