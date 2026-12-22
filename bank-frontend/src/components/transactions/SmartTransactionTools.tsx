import { useMemo, useState } from "react";
import { AlertTriangle, Download, Loader2, Search, Sparkles, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent } from "@/components/ui/card";
import { aiCopilotApi, type ParsedTransactionFilter } from "@/lib/api-client";
import { FormattedAnswer } from "@/components/ai/FormattedAnswer";
import { formatCurrency } from "@/lib/format";
import type { TransactionResponseDTO } from "@/types/api";
import { toast } from "sonner";

interface SmartTransactionToolsProps {
  transactions: TransactionResponseDTO[];
}

function maskAcc(acc?: string) {
  if (!acc || acc.length <= 4) return "XXXX";
  return `XXXX-XXXX-${acc.slice(-4)}`;
}

export function SmartTransactionTools({ transactions }: SmartTransactionToolsProps) {
  const [query, setQuery] = useState("");
  const [parsing, setParsing] = useState(false);
  const [activeFilter, setActiveFilter] = useState<ParsedTransactionFilter | null>(null);
  const [digest, setDigest] = useState<string | null>(null);
  const [digestLoading, setDigestLoading] = useState(false);

  const filtered = useMemo(() => {
    if (!activeFilter) return [];
    return transactions.filter((t) => {
      if (activeFilter.minAmount !== undefined && t.amount < activeFilter.minAmount) return false;
      if (activeFilter.maxAmount !== undefined && t.amount > activeFilter.maxAmount) return false;
      if (activeFilter.status) {
        const s = (t.status || "").toUpperCase();
        if (activeFilter.status === "SUCCESS" && s !== "SUCCESS" && s !== "COMPLETED") return false;
        if (activeFilter.status !== "SUCCESS" && s !== activeFilter.status) return false;
      }
      if (activeFilter.keyword) {
        const kw = activeFilter.keyword.toLowerCase();
        const hay = [
          t.senderName,
          t.receiverName,
          t.senderBankName,
          t.receiverBankName,
        ]
          .filter(Boolean)
          .join(" ")
          .toLowerCase();
        if (!hay.includes(kw)) return false;
      }
      return true;
    });
  }, [activeFilter, transactions]);

  const alertSignals = useMemo(() => {
    if (transactions.length === 0) return [];
    const avg = transactions.reduce((s, t) => s + t.amount, 0) / transactions.length;
    const highValue = transactions.filter((t) => t.amount >= Math.max(avg * 2, 100000));
    const failed = transactions.filter((t) => t.status === "FAILED" || t.status === "REVERSED");
    const items: string[] = [];
    if (highValue.length > 0) {
      items.push(`${highValue.length} high-value transfer(s) ≥ ${formatCurrency(Math.max(avg * 2, 100000))}`);
    }
    if (failed.length > 0) {
      items.push(`${failed.length} failed/reversed transfer(s) need review`);
    }
    return items;
  }, [transactions]);

  const handleSmartSearch = async () => {
    const trimmed = query.trim();
    if (!trimmed) {
      toast.error("Try e.g. 'transfers above ₹15,000 to Priya'");
      return;
    }
    setParsing(true);
    try {
      const parsed = await aiCopilotApi.parseTransactionFilter(trimmed);
      setActiveFilter(parsed);
      toast.success("Smart filter applied.");
    } catch {
      toast.error("Could not parse query right now.");
    } finally {
      setParsing(false);
    }
  };

  const handleExportMaskedCsv = () => {
    const rows = activeFilter ? filtered : transactions;
    if (rows.length === 0) {
      toast.error("No transactions to export.");
      return;
    }
    const header = ["Transaction ID", "From (Masked)", "Sender Bank", "To (Masked)", "Receiver Bank", "Amount (INR)", "Status", "Date"];
    const csvLines = [
      header.join(","),
      ...rows.map((t) =>
        [
          t.transactionId ?? "",
          maskAcc(t.senderAccountNumber),
          `"${(t.senderBankName || "").replace(/"/g, '""')}"`,
          maskAcc(t.receiverAccountNumber),
          `"${(t.receiverBankName || "").replace(/"/g, '""')}"`,
          t.amount.toFixed(2),
          t.status,
          t.transactionDate || "",
        ].join(",")
      ),
    ];
    const blob = new Blob([csvLines.join("\n")], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `double-ledger-masked-statement-${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
    URL.revokeObjectURL(url);
    toast.success(`Exported ${rows.length} masked transaction(s) to CSV.`);
  };

  const handleAiDigest = async () => {
    setDigestLoading(true);
    try {
      const res = await aiCopilotApi.ask(
        "Provide a concise monthly statement digest in Indian Rupees (₹): total inflow/outflow, top notable transfer, and one quick observation."
      );
      setDigest(res.answer);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : "AI digest unavailable.");
    } finally {
      setDigestLoading(false);
    }
  };

  return (
    <Card className="border-primary/20 bg-card/85 backdrop-blur-md">
      <CardContent className="space-y-3 p-4">
        <div className="flex flex-col gap-2 lg:flex-row lg:items-center">
          <form
            className="flex flex-1 gap-2"
            onSubmit={(e) => {
              e.preventDefault();
              void handleSmartSearch();
            }}
          >
            <div className="relative flex-1">
              <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
              <Input
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder='Smart search: e.g. "transfers above ₹15,000 to Priya"'
                className="pl-9"
              />
            </div>
            <Button type="submit" size="sm" disabled={parsing}>
              {parsing ? <Loader2 className="mr-1.5 h-3.5 w-3.5 animate-spin" /> : <Sparkles className="mr-1.5 h-3.5 w-3.5" />}
              Smart Filter
            </Button>
          </form>
          <div className="flex flex-wrap gap-2">
            <Button type="button" size="sm" variant="outline" onClick={handleExportMaskedCsv}>
              <Download className="mr-1.5 h-3.5 w-3.5" />
              Masked CSV
            </Button>
            <Button type="button" size="sm" variant="outline" onClick={() => void handleAiDigest()} disabled={digestLoading}>
              {digestLoading ? <Loader2 className="mr-1.5 h-3.5 w-3.5 animate-spin" /> : <Sparkles className="mr-1.5 h-3.5 w-3.5" />}
              AI Digest
            </Button>
          </div>
        </div>

        {alertSignals.length > 0 && (
          <div className="flex flex-wrap items-center gap-2 rounded-lg border border-warning/30 bg-warning/10 px-3 py-2 text-xs text-warning-foreground">
            <AlertTriangle className="h-3.5 w-3.5 text-warning" />
            <span className="font-semibold text-foreground">Alerts:</span>
            {alertSignals.map((msg) => (
              <Badge key={msg} variant="outline" className="border-warning/40 text-[11px] text-foreground">
                {msg}
              </Badge>
            ))}
          </div>
        )}

        {activeFilter && (
          <div className="space-y-2 rounded-lg border border-border bg-muted/40 p-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-1.5 text-xs">
                <span className="font-semibold">Matched {filtered.length} transfer(s):</span>
                {activeFilter.minAmount !== undefined && (
                  <Badge variant="secondary">Min {formatCurrency(activeFilter.minAmount)}</Badge>
                )}
                {activeFilter.maxAmount !== undefined && (
                  <Badge variant="secondary">Max {formatCurrency(activeFilter.maxAmount)}</Badge>
                )}
                {activeFilter.status && <Badge variant="secondary">{activeFilter.status}</Badge>}
                {activeFilter.keyword && <Badge variant="secondary">“{activeFilter.keyword}”</Badge>}
                {activeFilter.source && <Badge variant="outline" className="text-[10px]">{activeFilter.source}</Badge>}
              </div>
              <Button
                type="button"
                variant="ghost"
                size="sm"
                className="h-6 px-2 text-xs"
                onClick={() => {
                  setActiveFilter(null);
                  setQuery("");
                }}
              >
                <X className="mr-1 h-3 w-3" /> Clear
              </Button>
            </div>
            {filtered.length > 0 && (
              <div className="max-h-40 overflow-y-auto text-xs">
                {filtered.slice(0, 8).map((t) => (
                  <div key={t.transactionId} className="flex items-center justify-between border-t border-border/50 py-1.5">
                    <span className="truncate">
                      <strong>TXN #{t.transactionId}</strong> · {t.senderName} → {t.receiverName}
                    </span>
                    <span className="ml-2 shrink-0 font-semibold tabular-nums">
                      {formatCurrency(t.amount)}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {digest && (
          <div className="rounded-lg border border-primary/25 bg-primary/[0.04] p-3.5">
            <div className="mb-2 flex items-center justify-between text-xs font-semibold text-primary">
              <span className="flex items-center gap-1.5">
                <Sparkles className="h-3.5 w-3.5" /> AI Statement Digest (Read-Only)
              </span>
              <button type="button" onClick={() => setDigest(null)} className="text-muted-foreground hover:text-foreground">
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
            <FormattedAnswer content={digest} />
          </div>
        )}
      </CardContent>
    </Card>
  );
}
