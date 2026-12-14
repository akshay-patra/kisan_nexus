-- 022_mvp3_status_history_and_shipment_event_checks.sql
-- Align order_status_history and shipment_events CHECK constraints with full Stage 7 OrderStatus and ShipmentEventType enums.

ALTER TABLE order_status_history
    DROP CONSTRAINT IF EXISTS order_status_history_previous_status_check;

ALTER TABLE order_status_history
    ADD CONSTRAINT order_status_history_previous_status_check
    CHECK (previous_status IS NULL OR previous_status IN (
        'PENDING',
        'CONFIRMED',
        'AGGREGATING',
        'PREPARING',
        'READY_FOR_PICKUP',
        'PICKUP_SCHEDULED',
        'PICKED_UP',
        'DISPATCHED',
        'IN_TRANSIT',
        'DELIVERED',
        'COMPLETED',
        'CANCELLATION_REQUESTED',
        'CANCELLED',
        'DELIVERY_FAILED',
        'DISPUTED',
        'ON_HOLD'
    ));

ALTER TABLE order_status_history
    DROP CONSTRAINT IF EXISTS order_status_history_new_status_check;

ALTER TABLE order_status_history
    ADD CONSTRAINT order_status_history_new_status_check
    CHECK (new_status IN (
        'PENDING',
        'CONFIRMED',
        'AGGREGATING',
        'PREPARING',
        'READY_FOR_PICKUP',
        'PICKUP_SCHEDULED',
        'PICKED_UP',
        'DISPATCHED',
        'IN_TRANSIT',
        'DELIVERED',
        'COMPLETED',
        'CANCELLATION_REQUESTED',
        'CANCELLED',
        'DELIVERY_FAILED',
        'DISPUTED',
        'ON_HOLD'
    ));

ALTER TABLE shipment_events
    DROP CONSTRAINT IF EXISTS shipment_events_event_type_check;

ALTER TABLE shipment_events
    ADD CONSTRAINT shipment_events_event_type_check
    CHECK (event_type IN (
        'CREATED',
        'PICKUP_SCHEDULED',
        'PICKUP_REQUESTED',
        'PICKUP_RESCHEDULE_REQUESTED',
        'PICKUP_CONFIRMED',
        'PICKUP_RESCHEDULED',
        'PICKUP_CANCELLED',
        'PICKUP_STARTED',
        'PICKED_UP',
        'IN_TRANSIT',
        'ARRIVED_HUB',
        'OUT_FOR_DELIVERY',
        'DELIVERED',
        'DELAY_REPORTED',
        'CANCELLED'
    ));
