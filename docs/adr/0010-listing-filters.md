# ADR 0010: Local listing filters and sorting

Issue: #12. Status: accepted.

The Search feed is filtered locally once and the resulting collection is shared by list and map.
Filters combine with AND; missing facts do not satisfy an active range or bedroom filter. Location
means a usable map coordinate. Prices are compared in BRL minor units. Bedrooms means at least the
specified count. The city chip matches the listing’s stated city and uses choices from the unfiltered
Search feed. It combines with the existing filters and applies to both list and map. Price and area sort ascending; personal rating sorts descending. Missing sort values
come last and ties retain the original newest-first order.

Rating sorting subscribes to each listing's ratings only while selected and uses only the signed-in
member's rating. This is appropriate for small Searches but costs one listener per listing. Measure
latency, memory, and Firestore reads before rolling out to Searches exceeding 100 listings; at that
point reassess a bounded query or an access-controlled per-user projection. This is a review threshold,
not a hard limit or a measured performance guarantee.
