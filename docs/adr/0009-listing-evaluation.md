# ADR 0009: Listing evaluation

- Issue: #11
- Status: accepted

Status is shared on the listing, with the last writer and server timestamp. Missing status reads as New.
Each participant's rating is stored independently at `ratings/{uid}`, with one to five stars; selecting
the same rating removes it. Comments are stored at `comments/{id}`, ordered by server creation time.
Comments cannot be edited and may be deleted by their author. Former members are displayed neutrally.

Search membership gates access. Rules require the caller's identity on status, rating and comment writes,
server timestamps, valid status and rating values, and bounded comment text. No rating is averaged or
derived by AI. Deleting a listing uses the existing backend cascade for child collections.
