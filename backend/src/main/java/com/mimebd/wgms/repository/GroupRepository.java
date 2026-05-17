package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.Group;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface GroupRepository extends JpaRepository<Group, String> {
    List<Group> findByIsActiveTrue();
    List<Group> findByMonitorEnabledTrueAndWaGroupIdIsNotNull();
    Optional<Group> findByWaGroupId(String waGroupId);
}
