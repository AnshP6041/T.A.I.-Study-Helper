import React from 'react';
import { useCourses } from "@/providers/course-provider";
import { useParams } from "react-router";
import NotFound from "./NotFound.jsx";
import Loading from "./Loading.jsx";
import DocManager from "@/components/doc-management";
import AiChatbox from "@/components/ai-chatbox";
import { DocumentProvider } from "@/providers/document-provider";
import { ViewerProvider } from "@/providers/viewer-provider";
import { ChatProvider } from "@/providers/chat-provider";

const Course = () => {
    const { courses, loading } = useCourses();
    const { courseId } = useParams();

    if (loading) {
        return <Loading />;
    }

    const course = courses.find((c) => c.id === courseId);

    if (!course) {
        return <NotFound />;
    }

    return (
        <DocumentProvider courseId={courseId}>
            <ViewerProvider>
                <ChatProvider courseId={courseId}>
                    <div className="flex h-[100vh] w-full">
                        <div className="h-full w-1/2 min-w-0">
                            <DocManager />
                        </div>
                        <div className="h-full w-1/2 min-w-0 border-l-2 border-gray-300">
                            <AiChatbox />
                        </div>
                    </div>
                </ChatProvider>
            </ViewerProvider>
        </DocumentProvider>
    );
};

export default Course;