import test from "node:test";
import assert from "node:assert/strict";
import {
  downloadAuthenticatedAttachment,
  extractDownloadFilename,
} from "../src/lib/api/fileDownload";
import { ApiError } from "../src/lib/api/apiError";

test("extractDownloadFilename sanitizes paths and falls back safely", () => {
  assert.equal(
    extractDownloadFilename('attachment; filename="../../secret/proof.pdf"', "fallback.pdf"),
    "proof.pdf"
  );
  assert.equal(
    extractDownloadFilename("inline; filename=invoice-12.pdf; size=100", "fallback.pdf"),
    "invoice-12.pdf"
  );
  assert.equal(extractDownloadFilename(null, "delivery-proof-order-5"), "delivery-proof-order-5");
});

test("downloadAuthenticatedAttachment routes private file downloads through authenticated fetcher and propagates errors", async () => {
  const calls: string[] = [];
  const filename = await downloadAuthenticatedAttachment(
    "/api/farmer/stage7/orders/5/delivery-proof",
    "delivery-proof-order-5",
    async (path) => {
      calls.push(path);
      return {
        blob: new Blob(["%PDF-1.4\n"], { type: "application/pdf" }),
        contentType: "application/pdf",
        contentDisposition: 'attachment; filename="order-5-proof.pdf"',
      };
    }
  );
  assert.deepEqual(calls, ["/api/farmer/stage7/orders/5/delivery-proof"]);
  assert.equal(filename, "order-5-proof.pdf");

  await assert.rejects(
    () =>
      downloadAuthenticatedAttachment(
        "/api/farmer/stage9/messages/9/attachment",
        "msg-9",
        async () => {
          throw new ApiError({ status: 403, message: "Forbidden", code: "FORBIDDEN" });
        }
      ),
    (err: unknown) => err instanceof ApiError && err.status === 403
  );
});
