import { AssistantRuntimeProvider, useExternalStoreRuntime } from "@assistant-ui/react";
import { useCallback, useEffect, useMemo, useState } from "react";
import { toast } from "sonner";
import * as api from "@/lib/api";
import { useViewer } from "@/providers/viewer-provider";

const DRAFT_ID = "__draft__";

const convertMessage = (m) => ({
    id: m.id,
    role: m.role,
    content: [{ type: "text", text: m.content }],
    createdAt: new Date(m.createdAt),
    metadata: { custom: { documentIds: m.documentIds ?? [], sources: m.sources ?? [] } },
});

const latestDocumentIds = (msgs) =>
    [...msgs].reverse().find((m) => m.role === "assistant")?.documentIds ?? [];

export function ChatProvider({ courseId, children }) {
    const { openDocuments, getActiveContext } = useViewer();
    const [conversations, setConversations] = useState([]);
    const [threadId, setThreadId] = useState(DRAFT_ID);
    const [messages, setMessages] = useState([]);
    const [isRunning, setIsRunning] = useState(false);
    const [isLoading, setIsLoading] = useState(true);

    useEffect(() => {
        setIsLoading(true);
        setThreadId(DRAFT_ID);
        setMessages([]);
        api.listConversations(courseId)
            .then(setConversations)
            .catch((e) => toast.error(e.message))
            .finally(() => setIsLoading(false));
    }, [courseId]);

    const switchToThread = useCallback(async (id) => {
        setThreadId(id);
        setMessages([]);
        try {
            const msgs = await api.listMessages(id);
            setMessages(msgs);
            openDocuments(latestDocumentIds(msgs), { replace: true });
        } catch (e) {
            toast.error(e.message);
        }
    }, [openDocuments]);

    const onNew = useCallback(async (message) => {
        const text = message.content.filter((p) => p.type === "text").map((p) => p.text).join("\n").trim();
        if (!text) return;

        const tempId = `temp-${crypto.randomUUID()}`;
        setMessages((prev) => [...prev, {
            id: tempId, role: "user", content: text, documentIds: [], createdAt: new Date().toISOString(),
        }]);
        setIsRunning(true);
        try {
            let conversationId = threadId;
            if (conversationId === DRAFT_ID) {
                const conv = await api.createConversation(courseId, text.slice(0, 60));
                setConversations((prev) => [conv, ...prev]);
                setThreadId(conv.id);
                conversationId = conv.id;
            }
            const { userMessage, assistantMessage } = await api.sendMessage(conversationId, text, getActiveContext());
            setMessages((prev) => [...prev.filter((m) => m.id !== tempId), userMessage, assistantMessage]);
        } catch (e) {
            setMessages((prev) => prev.filter((m) => m.id !== tempId));
            toast.error(e.message);
        } finally {
            setIsRunning(false);
        }
    }, [threadId, courseId, getActiveContext]);

    const threadList = useMemo(() => ({
        threadId,
        isLoading,
        threads: conversations.map((c) => ({ id: c.id, status: "regular", title: c.title })),
        onSwitchToNewThread: () => { setThreadId(DRAFT_ID); setMessages([]); },
        onSwitchToThread: switchToThread,
        onRename: async (id, title) => {
            const updated = await api.renameConversation(id, title);
            setConversations((prev) => prev.map((c) => (c.id === id ? updated : c)));
        },
        onDelete: async (id) => {
            await api.deleteConversation(id);
            setConversations((prev) => prev.filter((c) => c.id !== id));
            if (id === threadId) { setThreadId(DRAFT_ID); setMessages([]); }
        },
    }), [threadId, isLoading, conversations, switchToThread]);

    const runtime = useExternalStoreRuntime({
        messages,
        isRunning,
        convertMessage,
        onNew,
        adapters: { threadList },
    });

    return <AssistantRuntimeProvider runtime={runtime}>{children}</AssistantRuntimeProvider>;
}