package com.orisonworks.fieldsync.repo;

import com.orisonworks.fieldsync.domain.Merchant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantRepository extends JpaRepository<Merchant, String> {
}
