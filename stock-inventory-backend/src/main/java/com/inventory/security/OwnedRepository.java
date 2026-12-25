package com.inventory.security;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

@NoRepositoryBean
public interface OwnedRepository<T extends Owned> extends JpaRepository<T,Long> {
  // Run queries for point reads too, so Hibernate applies the tenant predicate.
  @Override @Query("select e from #{#entityName} e where e.id=:id and e.workspaceId=:#{T(com.inventory.security.Workspace).id()}")
  Optional<T> findById(@Param("id") Long id);
  @Override @Query("select count(e)>0 from #{#entityName} e where e.id=:id and e.workspaceId=:#{T(com.inventory.security.Workspace).id()}")
  boolean existsById(@Param("id") Long id);
}
