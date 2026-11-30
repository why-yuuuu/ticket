-- Check-in used to update each ticket without synchronizing the aggregate order
-- status. Repair historical rows so the operator list cannot show an order as
-- pending after every ticket has already been used.
UPDATE ticket_order o
SET o.status = 'USED'
WHERE o.status = 'TICKET_ISSUED'
  AND EXISTS (
      SELECT 1
      FROM ticket t
      JOIN order_item oi ON oi.id = t.order_item_id
      WHERE oi.order_id = o.id
  )
  AND NOT EXISTS (
      SELECT 1
      FROM ticket t
      JOIN order_item oi ON oi.id = t.order_item_id
      WHERE oi.order_id = o.id
        AND t.status <> 'USED'
  );
