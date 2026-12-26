package repository;

import entity.Role;

public class RoleRepository extends AbstractRepository<Role> {
    public RoleRepository() {
        super(Role.class);
    }
}
