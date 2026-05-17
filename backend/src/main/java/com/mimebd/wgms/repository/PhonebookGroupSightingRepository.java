package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.PhonebookGroupSighting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PhonebookGroupSightingRepository extends JpaRepository<PhonebookGroupSighting, String> {

    Optional<PhonebookGroupSighting> findByContact_IdAndGroup_Id(String contactId, String groupId);

    @Query("SELECT s FROM PhonebookGroupSighting s JOIN FETCH s.group WHERE s.contact.id = :contactId")
    List<PhonebookGroupSighting> findByContactIdWithGroup(String contactId);
}
