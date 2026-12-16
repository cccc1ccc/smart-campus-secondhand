package com.must.secondhand.repository;

import com.must.secondhand.model.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByStudentNo(String studentNo);

    /** Row lock used to serialise per-seller writes (publishing cap, adding favorites). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockById(@Param("id") Long id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByStudentNo(String studentNo);

    /** Admin user table: newest first, optional match on name, number or e-mail. */
    @Query("""
            select u from User u
            where :q = ''
               or lower(u.name) like lower(concat('%', :q, '%'))
               or u.studentNo like concat('%', :q, '%')
               or lower(u.email) like lower(concat('%', :q, '%'))
            order by u.createdAt desc
            """)
    List<User> search(@Param("q") String query);
}
