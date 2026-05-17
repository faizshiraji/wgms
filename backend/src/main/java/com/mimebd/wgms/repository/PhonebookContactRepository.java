package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.ContactType;
import com.mimebd.wgms.entity.PhonebookContact;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PhonebookContactRepository extends JpaRepository<PhonebookContact, String> {

    Optional<PhonebookContact> findByPhoneSuffix(String phoneSuffix);

    List<PhonebookContact> findByContactTypeOrderByLastSeenAtDesc(ContactType contactType);

    List<PhonebookContact> findAllByOrderByLastSeenAtDesc();

    Optional<PhonebookContact> findByAgent_Id(String agentId);
}
