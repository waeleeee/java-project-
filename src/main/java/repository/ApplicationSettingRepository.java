package repository;

import entity.ApplicationSetting;
import jakarta.persistence.EntityManager;
import java.util.List;
import util.Db;

public class ApplicationSettingRepository {
    private EntityManager em() {
        return Db.em();
    }

    public List<ApplicationSetting> findAll() {
        return em().createQuery("SELECT s FROM ApplicationSetting s", ApplicationSetting.class).getResultList();
    }

    public ApplicationSetting findByKey(String key) {
        return em().find(ApplicationSetting.class, key);
    }

    public void save(ApplicationSetting setting) {
        em().persist(setting);
    }
}
