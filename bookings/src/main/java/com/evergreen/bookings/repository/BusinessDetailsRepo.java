package com.evergreen.bookings.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.evergreen.bookings.entity.BusinessDetails;
import com.evergreen.bookings.entity.User;

@Repository
public interface BusinessDetailsRepo extends JpaRepository<BusinessDetails, Integer> {
    BusinessDetails findByUser(User user);
}
