/** Error codes stored in `extraction.error`; the client maps each to a message (ExtractionError). */
export type ExtractionErrorCode =
  | 'invalid_url'
  | 'blocked_url'
  | 'robots_disallowed'
  | 'login_required'
  | 'page_not_found'
  | 'http_error'
  | 'unsupported_content'
  | 'too_large'
  | 'timeout'
  | 'unreachable'
  | 'rate_limited'
  | 'nothing_found'
  | 'unreadable_image'
  | 'unavailable'
  | 'internal';

export class ExtractionError extends Error {
  constructor(
    readonly code: ExtractionErrorCode,
    message: string = code,
  ) {
    super(message);
    this.name = 'ExtractionError';
  }
}
