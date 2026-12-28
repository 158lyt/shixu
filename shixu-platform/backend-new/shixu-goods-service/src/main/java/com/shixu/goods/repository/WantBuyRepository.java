package com.shixu.goods.repository;

import com.shixu.goods.entity.WantBuy;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface WantBuyRepository extends MongoRepository<WantBuy, ObjectId> {

    List<WantBuy> findByStatus(String status);
}
