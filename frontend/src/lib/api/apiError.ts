import type { ApiErrorResponsePayload } from "@/types/auth";

export type ApiErrorCode =
  | "VALIDATION_ERROR"
  | "UNAUTHORIZED"
  | "FORBIDDEN"
  | "NOT_FOUND"
  | "CONFLICT"
  | "UNPROCESSABLE_ENTITY"
  | "RATE_LIMITED"
  | "SERVICE_UNAVAILABLE"
  | "SERVER_ERROR"
  | "NETWORK_ERROR";

export class ApiError extends Error {
  readonly status: number;
  readonly code: ApiErrorCode;
  readonly retryAfterSeconds: number | null;
  readonly fieldErrors: Record<string, string>;

  constructor(options: {
    status: number;
    code: ApiErrorCode;
    message: string;
    retryAfterSeconds?: number | null;
    fieldErrors?: Record<string, string>;
  }) {
    super(options.message);
    this.name = "ApiError";
    this.status = options.status;
    this.code = options.code;
    this.retryAfterSeconds = options.retryAfterSeconds ?? null;
    this.fieldErrors = options.fieldErrors ?? {};
  }
}

export function extractErrorMessage(
  payload: unknown,
  fallback: string
): string {
  if (!payload || typeof payload !== "object") {
    return fallback;
  }
  const record = payload as ApiErrorResponsePayload;
  if (
    typeof record.message === "string" &&
    record.message.trim() &&
    record.message !== "No message available"
  ) {
    return record.message.trim();
  }
  if (Array.isArray(record.errors) && record.errors.length > 0) {
    const first = record.errors[0];
    if (
      first &&
      typeof first.defaultMessage === "string" &&
      first.defaultMessage.trim()
    ) {
      return first.defaultMessage.trim();
    }
  }
  if (
    typeof record.error === "string" &&
    record.error.trim() &&
    record.error !== "Internal Server Error"
  ) {
    return record.error.trim();
  }
  return fallback;
}

function extractFieldErrors(payload: unknown): Record<string, string> {
  const result: Record<string, string> = {};
  if (!payload || typeof payload !== "object") {
    return result;
  }
  const record = payload as ApiErrorResponsePayload;
  if (record.fieldErrors && typeof record.fieldErrors === "object" && !Array.isArray(record.fieldErrors)) {
    for (const [field, msg] of Object.entries(record.fieldErrors)) {
      if (field.trim() && typeof msg === "string" && msg.trim()) {
        result[field] = msg.trim();
      }
    }
  }
  if (Array.isArray(record.errors)) {
    for (const item of record.errors) {
      if (
        item &&
        typeof item.field === "string" &&
        item.field.trim() &&
        typeof item.defaultMessage === "string" &&
        item.defaultMessage.trim() &&
        !(item.field in result)
      ) {
        result[item.field] = item.defaultMessage.trim();
      }
    }
  }
  return result;
}

function parseRetryAfter(retryAfterHeader: string | null): number | null {
  if (!retryAfterHeader) return null;
  const parsed = Number.parseInt(retryAfterHeader.trim(), 10);
  if (Number.isFinite(parsed) && parsed > 0) {
    return parsed;
  }
  return null;
}

export function normalizeHttpApiError(
  status: number,
  payload: unknown,
  retryAfterHeader: string | null = null
): ApiError {
  const retryAfterSeconds = parseRetryAfter(retryAfterHeader);
  const fieldErrors = extractFieldErrors(payload);

  const defaultMessageByStatus: Record<number, { code: ApiErrorCode; message: string }> = {
    400: {
      code: "VALIDATION_ERROR",
      message: "Please check the submitted information and try again.",
    },
    401: {
      code: "UNAUTHORIZED",
      message: "Your session has expired or credentials are invalid. Please sign in again.",
    },
    403: {
      code: "FORBIDDEN",
      message: "You do not have permission to perform this action.",
    },
    404: {
      code: "NOT_FOUND",
      message: "The requested resource could not be found.",
    },
    409: {
      code: "CONFLICT",
      message: "This request conflicts with existing account or resource data.",
    },
    413: {
      code: "VALIDATION_ERROR",
      message: "Uploaded file exceeds maximum allowed size.",
    },
    422: {
      code: "UNPROCESSABLE_ENTITY",
      message: "The submitted data could not be processed.",
    },
    429: {
      code: "RATE_LIMITED",
      message: retryAfterSeconds
        ? `Too many requests. Please wait ${retryAfterSeconds} seconds and try again.`
        : "Too many requests. Please wait a moment before trying again.",
    },
    503: {
      code: "SERVICE_UNAVAILABLE",
      message: "Service is temporarily unavailable. Please try again shortly.",
    },
  };

  const mapped = defaultMessageByStatus[status] ?? {
    code: "SERVER_ERROR" as ApiErrorCode,
    message: "An unexpected server error occurred. Please try again later.",
  };

  const rawMessage = extractErrorMessage(payload, mapped.message);
  const safeMessage = status >= 500 && status !== 503 ? mapped.message : rawMessage;

  return new ApiError({
    status,
    code: mapped.code,
    message: safeMessage,
    retryAfterSeconds,
    fieldErrors,
  });
}

export function normalizeNetworkError(): ApiError {
  return new ApiError({
    status: 0,
    code: "NETWORK_ERROR",
    message: "Unable to reach the server. Check your connection and try again.",
  });
}
