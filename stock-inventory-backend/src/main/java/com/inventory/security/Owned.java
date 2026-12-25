package com.inventory.security;

import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;

@MappedSuperclass
public abstract class Owned {
  @TenantId @Column(name="workspace_id",nullable=false,updatable=false)
  @com.fasterxml.jackson.annotation.JsonIgnore
  private Long workspaceId;

  @PostLoad @PreUpdate @PreRemove
  private void checkOwner(){
    if(workspaceId==null || workspaceId!=Workspace.id())
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
  }
}
