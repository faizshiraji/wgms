package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.GroupWatchNumber;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GroupWatchNumberRepository extends JpaRepository<GroupWatchNumber, String> {
    List<GroupWatchNumber> findByGroup_IdOrderByCreatedAtAsc(String groupId);
    void deleteByGroup_Id(String groupId);
}
