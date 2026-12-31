package com.onlineexam.platform.repository;

import com.onlineexam.platform.entity.User;
import com.onlineexam.platform.entity.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    @EntityGraph(attributePaths = "classroom")
    Optional<User> findWithClassroomByUserId(Long userId);
    int countByClassroom_ClassroomId(Long classroomClassroomId);
    Page<User> findByRole(UserRole role, Pageable pageable);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndUserIdNot(String email, Long userId);
    int countByRoleAndIsActiveIsTrue(UserRole role);
    boolean existsByUsernameIgnoreCase(String username);
    @Query("""
    SELECT u
    FROM User u
    JOIN FETCH u.classroom c
    WHERE u.role = :role
      AND c.classroomId IN :classroomIds
    ORDER BY c.className ASC, u.fullName ASC, u.userId ASC
""")
    List<User> findStudentsByClassroomIds(
            @Param("classroomIds") Collection<Long> classroomIds,
            @Param("role") UserRole role
    );
}
