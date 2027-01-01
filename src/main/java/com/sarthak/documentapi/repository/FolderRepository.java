package com.sarthak.documentapi.repository;

import com.sarthak.documentapi.entity.Folder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FolderRepository extends JpaRepository<Folder, Long> {

    List<Folder> findAllByUser_IdOrderByNameAsc(Long userId);

    Optional<Folder> findByIdAndUser_Id(Long id, Long userId);

    Optional<Folder> findByNameIgnoreCaseAndUser_Id(
            String name, Long userId
    );
}