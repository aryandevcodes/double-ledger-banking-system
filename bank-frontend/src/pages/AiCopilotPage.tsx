import { useEffect, useState } from "react";
import { Bot, Check, Copy, Loader2, Lock, Send, ShieldCheck, Sparkles, Trash2 } from "lucide-react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Badge } from "@/components/ui/badge";
import { aiCopilotApi, type AiStatusResponse } from "@/lib/api-client";
import { FormattedAnswer } from "@/components/ai/FormattedAnswer";
import { useAuth } from "@/contexts/AuthContext";
import { toast } from "sonner";

interface ChatMessage {
  role: "user" | "assistant";
  text: string;
  roleScope?: string[];
}

const CUSTOMER_PROMPTS = [
  "What is my live derived ledger balance across all accounts?",
  "Summarize my last 5 transactions in a table.",
  "Compare my total credits vs total debits.",
  "Which transfer was my largest recent transaction?",
];

const PRIVILEGED_PROMPTS = [
  "Verify global double-entry ledger integrity (credits vs debits).",
  "Summarize recent transactions and highlight any unusual amounts.",
  "Show my account overview and active UPI profile count.",
  "Check whether any transfers are pending, failed, or reversed.",
];

export default function AiCopilotPage() {
  const { user } = useAuth();
  const [status, setStatus] = useState<AiStatusResponse | null>(null);
  const [question, setQuestion] = useState("");
  const [loading, setLoading] = useState(false);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [copiedIdx, setCopiedIdx] = useState<number | null>(null);

  const isPrivileged = Boolean(
    user?.roles?.some((r) => ["ROLE_ADMIN", "ROLE_AUDITOR", "ROLE_MANAGER"].includes(r))
  );

  useEffect(() => {
    aiCopilotApi
      .getStatus()
      .then(setStatus)
      .catch(() => setStatus({ enabled: false, readOnly: true, engine: "Spring AI 2.0" }));
  }, []);

  const handleCopy = async (text: string, idx: number) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedIdx(idx);
      toast.success("Copied response to clipboard.");
      window.setTimeout(() => setCopiedIdx(null), 1500);
    } catch {
      toast.error("Unable to copy text.");
    }
  };

  const handleAsk = async (promptText?: string) => {
    const query = (promptText ?? question).trim();
    if (!query) {
      toast.error("Please enter a question first.");
      return;
    }
    if (query.length > 500) {
      toast.error("Question must be 500 characters or fewer.");
      return;
    }

    setMessages((prev) => [...prev, { role: "user", text: query }]);
    setQuestion("");
    setLoading(true);

    try {
      const response = await aiCopilotApi.ask(query);
      setMessages((prev) => [
        ...prev,
        { role: "assistant", text: response.answer, roleScope: response.roleScope },
      ]);
    } catch (error) {
      const message = error instanceof Error ? error.message : "Failed to reach AI Copilot.";
      toast.error(message);
      setMessages((prev) => [
        ...prev,
        { role: "assistant", text: message },
      ]);
    } finally {
      setLoading(false);
    }
  };

  const quickPrompts = isPrivileged ? PRIVILEGED_PROMPTS : CUSTOMER_PROMPTS;

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
            <Bot className="h-6 w-6 text-primary" />
            Banking AI Copilot
          </h1>
          <p className="text-sm text-muted-foreground">
            Read-only, role-scoped assistant powered by Spring AI 2.0 over your live double-entry ledger.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Badge variant="outline" className="gap-1">
            <Lock className="h-3 w-3" /> Read-Only
          </Badge>
          <Badge variant={status?.enabled ? "default" : "secondary"} className="gap-1">
            <ShieldCheck className="h-3 w-3" />
            {status?.enabled ? "AI Online" : "AI Disabled"}
          </Badge>
          {messages.length > 0 && (
            <Button
              variant="ghost"
              size="sm"
              onClick={() => setMessages([])}
              disabled={loading}
              className="gap-1 text-muted-foreground"
            >
              <Trash2 className="h-3.5 w-3.5" />
              Clear
            </Button>
          )}
        </div>
      </div>

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="flex items-center gap-2 text-base">
            <Sparkles className="h-4 w-4 text-primary" />
            Ask your ledger
          </CardTitle>
          <CardDescription>
            Identifiers are automatically masked before reaching the model. No write actions can ever be performed here.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid gap-2 sm:grid-cols-2">
            {quickPrompts.map((prompt) => (
              <button
                key={prompt}
                type="button"
                disabled={loading || !status?.enabled}
                onClick={() => void handleAsk(prompt)}
                className="rounded-xl border border-border bg-muted/40 p-3 text-left text-xs text-muted-foreground transition hover:border-primary/40 hover:bg-muted disabled:cursor-not-allowed disabled:opacity-60"
              >
                {prompt}
              </button>
            ))}
          </div>

          <div className="max-h-[420px] space-y-3 overflow-y-auto pr-1">
            {messages.map((msg, idx) => (
              <div
                key={idx}
                className={`rounded-xl p-3.5 ${
                  msg.role === "user"
                    ? "ml-auto max-w-[82%] bg-primary text-primary-foreground"
                    : "mr-auto max-w-[92%] border border-border bg-muted/40"
                }`}
              >
                {msg.role === "user" ? (
                  <p className="text-sm">{msg.text}</p>
                ) : (
                  <div className="space-y-2">
                    <FormattedAnswer content={msg.text} />
                    <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
                      <div className="flex flex-wrap gap-1">
                        {msg.roleScope?.map((role) => (
                          <Badge key={role} variant="outline" className="text-[10px]">
                            {role}
                          </Badge>
                        ))}
                      </div>
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-6 px-2 text-[11px] text-muted-foreground"
                        onClick={() => void handleCopy(msg.text, idx)}
                      >
                        {copiedIdx === idx ? (
                          <Check className="mr-1 h-3 w-3 text-success" />
                        ) : (
                          <Copy className="mr-1 h-3 w-3" />
                        )}
                        {copiedIdx === idx ? "Copied" : "Copy"}
                      </Button>
                    </div>
                  </div>
                )}
              </div>
            ))}
            {loading && (
              <div className="flex items-center gap-2 text-sm text-muted-foreground">
                <Loader2 className="h-4 w-4 animate-spin" />
                Querying live verified ledger context...
              </div>
            )}
          </div>

          <form
            className="space-y-1.5"
            onSubmit={(e) => {
              e.preventDefault();
              void handleAsk();
            }}
          >
            <div className="flex gap-2">
              <Input
                value={question}
                onChange={(e) => setQuestion(e.target.value)}
                placeholder={
                  status?.enabled
                    ? "Ask about your balance, recent transactions, or ledger integrity..."
                    : "Set AI_ENABLED=true and OPENAI_API_KEY on the backend to enable"
                }
                maxLength={500}
                disabled={loading || !status?.enabled}
              />
              <Button type="submit" disabled={loading || !status?.enabled || !question.trim()}>
                <Send className="h-4 w-4" />
              </Button>
            </div>
            <p className="text-right text-[11px] text-muted-foreground">
              {question.length}/500
            </p>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
