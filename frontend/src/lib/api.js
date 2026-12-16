const courseResponseDtoToCourse = (dto) => {
    return{
        id: dto.id,
        title: dto.title,
        color: dto.color
    };
};

const documentResponseDtoToDocument = (dto) => {
    return {
        id: dto.id,
        courseId: dto.courseId,
        fileName: dto.fileName,
        fileType: dto.fileType,
        status: dto.status,
        url: dto.url,
        previewUrl: dto.previewUrl,
        duplicateOfId: dto.duplicateOfId
    }
}

const conversationResponseDtoToConversation = (dto) => {
    return {
        id: dto.id,
        courseId: dto.courseId,
        title: dto.title,
        createdAt: dto.createdAt,
        updatedAt: dto.updatedAt,
    }
}

const messageResponseDtoToMessage = (dto) => {
    return {
        id: dto.id,
        conversationId: dto.conversationId,
        role: dto.role,
        content: dto.content,
        documentIds: dto.documentIds ?? [],
        createdAt: dto.createdAt,
        sources: dto.sources ?? []
    };
}

const getMessage = async (res) => {
    try {
        const errorRes = await res.json();
        return errorRes.error;
    } catch {
        return `Request error, is backend running?: ${res.status} ${res.statusText}`
    }
};

//Courses

export const createCourse = async(req) => {
    const res = await fetch("/api/v1/courses", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
        },
        body: JSON.stringify(req)
    });

    if(!res.ok) {
        throw new Error(await getMessage(res));
    }

    return courseResponseDtoToCourse(await res.json());
};

export const listCourses = async() => {
    const res = await fetch("/api/v1/courses", {
        method: "GET",
        headers: {
            "Content-Type": "application/json",
        }
    });

    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
    const dtos = await res.json();
    return dtos.map((dto) => courseResponseDtoToCourse(dto));
};

export const updateCourse = async(
    id, req
) => {
    const res = await fetch(`/api/v1/courses/${id}`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json",
        },
        body: JSON.stringify(req)
    });
    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
    return courseResponseDtoToCourse(await res.json());
}

export const deleteCourse = async(
    id
) => {
    const res = await fetch(`/api/v1/courses/${id}`, {
        method: "DELETE",
        headers: {
            "Content-Type": "application/json",
        }
    });
    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
}

//Documents

export const createDocument = async (req) => {
    const formData = new FormData();

    formData.append("courseId", req.courseId);
    formData.append("fileName", req.fileName);
    formData.append("fileType", req.fileType);
    formData.append("file", req.file);

    const res = await fetch('/api/v1/documents', {
        method: "POST",
        body: formData
    });

    if(!res.ok) {
        let body = {};
        try { body = await res.json(); } catch { /* not json */ }
        const err = new Error(body.error || `Upload failed: ${res.status} ${res.statusText}`);
        err.existingDocumentId = body.existingDocumentId;
        throw err;
    }

    return documentResponseDtoToDocument(await res.json());
}

export const reprocessDocument = async (id) => {
    const res = await fetch(`/api/v1/documents/${id}/reprocess`, { method: "POST" });
    if (!res.ok) {
        let body = {};
        try { body = await res.json(); } catch { /* not json */ }
        throw new Error(body.error || `Retry failed: ${res.status} ${res.statusText}`);
    }
    return documentResponseDtoToDocument(await res.json());
};

export const listDocuments = async(courseId) => {
    const res = await fetch(`/api/v1/documents?courseId=${courseId}`, {
        method: "GET",
        headers: {
            "Content-Type": "application/json",
        }
    });

    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
    const dtos = await res.json();
    return dtos.map((dto) => documentResponseDtoToDocument(dto));
}

export const deleteDocument = async(id) => {
    const res = await fetch(`/api/v1/documents/${id}`, {
        method: "DELETE",
        headers: {
            "Content-Type": "application/json",
        }
    });
    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
}

//Conversations

export const listConversations = async(courseId) => {
    const res = await fetch(`/api/v1/courses/${courseId}/conversations`, {
        method: "GET",
    });
    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
    const dtos = await res.json()
    return dtos.map((dto) => conversationResponseDtoToConversation(dto));
}

export const createConversation = async(courseId, title) => {
    const res = await fetch(`/api/v1/courses/${courseId}/conversations`, {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
        },
        body: JSON.stringify({ title })
    });
    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
    return conversationResponseDtoToConversation(await res.json());
}

export const renameConversation = async(id, title) => {
    const res = await fetch(`/api/v1/conversations/${id}`, {
        method: "PATCH",
        headers: {
            "Content-Type": "application/json",
        },
        body: JSON.stringify({ title })
    });
    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
    return conversationResponseDtoToConversation(await res.json());
}

export const deleteConversation = async(id) => {
    const res = await fetch(`/api/v1/conversations/${id}`, {
        method: "DELETE",
    });
    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
}

//Messages

export const listMessages = async(convoId) => {
    const res = await fetch(`/api/v1/conversations/${convoId}/messages`, {
        method: "GET",
    });
    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
    const dtos = await res.json()
    return dtos.map((dto) => messageResponseDtoToMessage(dto));
}

export const sendMessage = async(convoId, content, context) => {
    const res = await fetch(`/api/v1/conversations/${convoId}/messages`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
            content,
            documentId: context?.documentId ?? null,
            pageNumber: context?.pageNumber ?? null,
        }),
    });
    if(!res.ok) {
        throw new Error(await getMessage(res));
    }
    const dto = await res.json();
    return {
        userMessage: messageResponseDtoToMessage(dto.userMessage),
        assistantMessage: messageResponseDtoToMessage(dto.assistantMessage),
    };
}