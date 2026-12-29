package com.ecommerce.oms.repository;

import com.ecommerce.oms.entity.ReturnRequestEntity;
import com.ecommerce.oms.entity.ReturnStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReturnRepository extends JpaRepository<ReturnRequestEntity, Long> {

    List<ReturnRequestEntity> findByOrderIdOrderByRequestedAtDesc(Long orderId);

    List<ReturnRequestEntity> findAllByOrderByRequestedAtDesc();

    boolean existsByOrderIdAndStatusIn(Long orderId, List<ReturnStatus> statuses);
}
