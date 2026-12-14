package com.must.secondhand.repository;

import com.must.secondhand.model.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByStudentNo(String studentNo);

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
