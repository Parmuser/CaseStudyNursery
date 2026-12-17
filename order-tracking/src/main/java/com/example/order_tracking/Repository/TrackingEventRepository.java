package com.example.order_tracking.Repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.order_tracking.Entity.OrderTracking;
import com.example.order_tracking.Entity.TrackingEvent;


public interface TrackingEventRepository
        extends JpaRepository<TrackingEvent, Long> {

    List<TrackingEvent> findByTrackingOrderByEventTimeAsc(
            OrderTracking tracking
    );
}

