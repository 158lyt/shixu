package com.shixu.user.repository;

import com.shixu.user.entity.LoginLog;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface LoginLogRepository extends MongoRepository<LoginLog, ObjectId> {
}
