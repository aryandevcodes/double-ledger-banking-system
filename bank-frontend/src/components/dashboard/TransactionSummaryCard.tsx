import { useMemo, useState } from "react";
import { Link } from "react-router-dom";
import {
  ArrowDownLeft,
  ArrowRight,
  ArrowUpRight,
  Bot,
  Loader2,
  Sparkles,
  TrendingUp,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { aiCopilotApi } from "@/lib/api-client";
import { FormattedAnswer } from "@/components/ai/FormattedAnswer";
import { formatCurrency } from "@/lib/format";
import type { TransactionResponseDTO } from "@/types/api";
import { toast } from "sonner";

interface TransactionSummaryCardProps {
  mode: "self" | "global";
  transactions: TransactionResponseDTO[];
  accountNumbers?: Set<string>;
}

export function TransactionSummaryCard({
  mode,
  transactions,
  accountNumbers,
}: TransactionSummaryCardProps) {
  const [aiSummary, setAiSummary] = useState<string | null>(null);
  const [aiLoading, setAiLoading] = useState(false);

  const stats = useMemo(() => {
    const completed = transactions.filter(
      (t) => t.status === "COMPLETED" || t.status === "SUCCESS"
    );
    const pending = transactions.filter(
      (t) => t.status === "PENDING" || t.status === "PROCESSING" || t.status === "INITIATED"
    ).length;
    const failed = transactions.filter(
      (t) => t.status === "FAILED" || t.status === "REVERSED"
    ).length;

    const largest = completed.reduce(
      (max, t) => (t.amount > max ? t.amount : max),
      0
    );

    if (mode === "self" && accountNumbers) {
      const sent = completed
        .filter((t) => accountNumbers.has(t.senderAccountNumber))
        .reduce((sum, t) => sum + t.amount, 0);
      const received = completed
        .filter((t) => accountNumbers.has(t.receiverAccountNumber))
        .reduce((sum, t) => sum + t.amount, 0);
      const net = received - sent;
      const total = sent + received;
      const creditPct = total > 0 ? Math.round((received / total) * 100) : 50;
      return {
        sent,
        received,
        net,
        creditPct,
        totalVolume: total,
        avg: completed.length > 0 ? Math.round(total / completed.length) : 0,
        largest,
        completedCount: completed.length,
        pending,
        failed,
      };
    }

    const totalVolume = completed.reduce((sum, t) => sum + t.amount, 0);
    return {
      sent: 0,
      received: 0,
      net: totalVolume,
      creditPct: 100,
      totalVolume,
      avg: completed.length > 0 ? Math.round(totalVolume / completed.length) : 0,
      largest,
      completedCount: completed.length,
      pending,
      failed,
    };
  }, [mode, transactions, accountNumbers]);

  const handleGenerateAiSummary = async () => {
    setAiLoading(true);
    try {
      const prompt =
        mode === "self"
          ? "Give a concise 3-bullet transaction summary of my account: total credited, total debited, net balance, and largest recent transfer."
          : "Verify global double-entry ledger integrity and give a concise 3-bullet executive summary of transaction volume and status.";
      const res = await aiCopilotApi.ask(prompt);
      setAiSummary(res.answer);
    } catch (err) {
      const msg = err instanceof Error ? err.message : "AI Copilot is currently unavailable.";
      toast.error(msg);
    } finally {
      setAiLoading(false);
    }
  };

  return (
    <Card className="border-primary/20 bg-gradient-to-br from-card via-card to-primary/[0.03]">
      <CardHeader className="flex flex-col gap-3 pb-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <CardTitle className="flex items-center gap-2 text-base">
            <TrendingUp className="h-4 w-4 text-primary" />
            {mode === "self" ? "My Transaction Summary" : "Executive Transaction Summary"}
            <Badge variant="outline" className="text-[10px] font-medium">
              Live
            </Badge>
          </CardTitle>
          <CardDescription>
            {mode === "self"
              ? "Instant breakdown of credits, debits, net flow, and largest transfer across your accounts."
              : "Instant overview of ledger-backed transfer volume, average size, and settlement health."}
          </CardDescription>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Button
            size="sm"
            variant="default"
            onClick={() => void handleGenerateAiSummary()}
            disabled={aiLoading}
          >
            {aiLoading ? (
              <Loader2 className="mr-1.5 h-3.5 w-3.5 animate-spin" />
            ) : (
              <Sparkles className="mr-1.5 h-3.5 w-3.5" />
            )}
            AI Summary
          </Button>
          <Button size="sm" variant="outline" asChild>
            <Link to="/ai-copilot">
              <Bot className="mr-1.5 h-3.5 w-3.5" />
              Copilot
              <ArrowRight className="ml-1 h-3 w-3" />
            </Link>
          </Button>
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        {mode === "self" ? (
          <>
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <div className="rounded-lg border border-border bg-muted/30 p-3">
                <p className="flex items-center gap-1 text-xs text-muted-foreground">
                  <ArrowDownLeft className="h-3.5 w-3.5 text-success" /> Total Credited
                </p>
                <p className="mt-1 text-lg font-bold tabular-nums text-success">
                  {formatCurrency(stats.received)}
                </p>
              </div>
              <div className="rounded-lg border border-border bg-muted/30 p-3">
                <p className="flex items-center gap-1 text-xs text-muted-foreground">
                  <ArrowUpRight className="h-3.5 w-3.5 text-destructive" /> Total Debited
                </p>
                <p className="mt-1 text-lg font-bold tabular-nums text-destructive">
                  {formatCurrency(stats.sent)}
                </p>
              </div>
              <div className="rounded-lg border border-border bg-muted/30 p-3">
                <p className="text-xs text-muted-foreground">Net Cashflow</p>
                <p className="mt-1 text-lg font-bold tabular-nums">
                  {formatCurrency(stats.net)}
                </p>
              </div>
              <div className="rounded-lg border border-border bg-muted/30 p-3">
                <p className="text-xs text-muted-foreground">Largest Transfer</p>
                <p className="mt-1 text-lg font-bold tabular-nums">
                  {formatCurrency(stats.largest)}
                </p>
              </div>
            </div>

            <div className="space-y-1.5">
              <div className="flex justify-between text-xs text-muted-foreground">
                <span>Inflow ({stats.creditPct}%)</span>
                <span>Outflow ({100 - stats.creditPct}%)</span>
              </div>
              <div className="flex h-2 w-full overflow-hidden rounded-full bg-muted">
                <div
                  className="bg-success transition-all"
                  style={{ width: `${stats.creditPct}%` }}
                />
                <div
                  className="bg-destructive/80 transition-all"
                  style={{ width: `${100 - stats.creditPct}%` }}
                />
              </div>
            </div>
          </>
        ) : (
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-lg border border-border bg-muted/30 p-3">
              <p className="text-xs text-muted-foreground">Total Volume</p>
              <p className="mt-1 text-lg font-bold tabular-nums">
                {formatCurrency(stats.totalVolume)}
              </p>
            </div>
            <div className="rounded-lg border border-border bg-muted/30 p-3">
              <p className="text-xs text-muted-foreground">Average Transfer</p>
              <p className="mt-1 text-lg font-bold tabular-nums">
                {formatCurrency(stats.avg)}
              </p>
            </div>
            <div className="rounded-lg border border-border bg-muted/30 p-3">
              <p className="text-xs text-muted-foreground">Largest Transfer</p>
              <p className="mt-1 text-lg font-bold tabular-nums">
                {formatCurrency(stats.largest)}
              </p>
            </div>
            <div className="rounded-lg border border-border bg-muted/30 p-3">
              <p className="text-xs text-muted-foreground">Settlement Health</p>
              <p className="mt-1 text-sm font-semibold tabular-nums">
                <span className="text-success">{stats.completedCount} settled</span>
                {" · "}
                <span className="text-warning">{stats.pending} pending</span>
                {" · "}
                <span className="text-destructive">{stats.failed} exceptions</span>
              </p>
            </div>
          </div>
        )}

        {aiSummary && (
          <div className="rounded-xl border border-primary/25 bg-primary/[0.04] p-3.5">
            <div className="mb-2 flex items-center gap-1.5 text-xs font-semibold text-primary">
              <Sparkles className="h-3.5 w-3.5" />
              Spring AI 2.0 Verified Summary (Read-Only)
            </div>
            <FormattedAnswer content={aiSummary} />
          </div>
        )}
      </CardContent>
    </Card>
  );
}
