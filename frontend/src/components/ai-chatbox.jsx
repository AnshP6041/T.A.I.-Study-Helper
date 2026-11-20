import { Thread } from "@/components/assistant-ui/thread.aui";
import { ThreadList } from "@/components/assistant-ui/thread-list.aui";

const AiChatbox = () => {
    return (
        <div className="chat-theme flex h-full min-h-0 bg-background text-foreground">
            <aside className="w-60 shrink-0 overflow-y-auto border-r p-2">
                <ThreadList />
            </aside>
            <div className="min-h-0 min-w-0 flex-1">
                <Thread />
            </div>
        </div>
    );
};

export default AiChatbox;