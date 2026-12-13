import { apiClient } from "./apiClient";

export type DownloadedBlobResult = Awaited<ReturnType<typeof apiClient.requestBlob>>;

export function extractDownloadFilename(
  contentDisposition: string | null | undefined,
  fallbackFilename: string
): string {
  if (contentDisposition) {
    const quotedMatch = /filename="([^"]+)"/i.exec(contentDisposition);
    const rawMatch = quotedMatch ?? /filename=([^;]+)/i.exec(contentDisposition);
    if (rawMatch?.[1]) {
      const cleaned = rawMatch[1].trim().replace(/^["']|["']$/g, "");
      const base = cleaned.split(/[\\/]/).pop()?.trim();
      if (base) return base;
    }
  }
  return fallbackFilename;
}

/**
 * Fetches a private authenticated binary resource via apiClient.requestBlob,
 * triggers browser download, and revokes the temporary object URL cleanly.
 */
export async function downloadAuthenticatedAttachment(
  path: string,
  fallbackFilename: string,
  fetcher: (requestPath: string) => Promise<DownloadedBlobResult> = (p) => apiClient.requestBlob(p)
): Promise<string> {
  const { blob, contentDisposition } = await fetcher(path);
  const filename = extractDownloadFilename(contentDisposition, fallbackFilename);

  if (typeof window !== "undefined" && typeof document !== "undefined") {
    const objectUrl = URL.createObjectURL(blob);
    try {
      const anchor = document.createElement("a");
      anchor.href = objectUrl;
      anchor.download = filename;
      anchor.rel = "noopener noreferrer";
      document.body.appendChild(anchor);
      anchor.click();
      document.body.removeChild(anchor);
    } finally {
      URL.revokeObjectURL(objectUrl);
    }
  }

  return filename;
}
