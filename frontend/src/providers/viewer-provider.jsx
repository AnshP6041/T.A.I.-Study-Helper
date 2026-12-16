import { createContext, useCallback, useContext, useEffect, useRef, useState } from "react";
import { useDocuments } from "@/providers/document-provider";

const ViewerContext = createContext(null);

export function ViewerProvider({ children }) {
    const { documents, selectDocument, selectedDocument } = useDocuments();
    const viewerRef = useRef(null);
    const pendingOpenRef = useRef(new Set());
    const pendingIdsRef = useRef([]);
    const pendingPageRef = useRef(new Map());
    const layoutReadyRef = useRef(null);
    const [err, setErr] = useState();
    const [inTabDocuments, setInTabDocuments] = useState([]);
    const [viewerReady, setViewerReady] = useState(false);
    const pageByDocRef = useRef(new Map());
    const selectedDocRef = useRef(null);
    selectedDocRef.current = selectedDocument;

    const onPageChange = useCallback((e) => {
        pageByDocRef.current.set(e.documentId, e.pageNumber);
    }, []);

    const getActiveContext = useCallback(() => {
        const doc = selectedDocRef.current;
        if (!doc) return null;
        return {
            documentId: doc.status === "DUPLICATE" && doc.duplicateOfId ? doc.duplicateOfId : doc.id,
            pageNumber: pageByDocRef.current.get(doc.id) ?? 1,
        };
    }, []);

    const getDocumentManager = async () => {
        const registry = await viewerRef.current?.registry;
        if (!registry) return null;

        return registry
            .getPlugin("document-manager")
            .provides();
    };
    const scrollTo = async (documentId, pageNumber) => {
        const registry = await viewerRef.current?.registry;
        registry?.getPlugin("scroll")?.provides()
            .forDocument(documentId)
            .scrollToPage({ pageNumber, behavior: "smooth" });
    };
    const openSource = async ({ documentId, pageNumber }) => {
        const doc = documents.find((d) => d.id === documentId);
        if (!doc) { setErr("That document has been deleted."); return; }

        if (inTabDocuments.some((t) => t.id === documentId)) {
            await changeActiveTab(documentId);
            await scrollTo(documentId, pageNumber);
        } else {
            pendingPageRef.current.set(documentId, pageNumber);
            await addDocToTab(doc);
        }
    };
    layoutReadyRef.current = (e) => {
        const page = pendingPageRef.current.get(e.documentId);
        if (page == null) return;
        pendingPageRef.current.delete(e.documentId);
        scrollTo(e.documentId, page);
    };
    const onLayoutReady = useCallback((e) => layoutReadyRef.current(e), []);
    const addDocToTab = async (doc) => {
        const docMan = await getDocumentManager();
        if(!docMan) return;

        if (inTabDocuments.some((d) => d.id === doc.id)) {
            await docMan.setActiveDocument(doc.id);
            selectDocument(doc.id);
            return;
        }
        if (!doc.previewUrl) {
            pendingOpenRef.current.add(doc.id);
            setErr("This presentation is still being converted. It will open once converted.");
            return;
        }

        await docMan.openDocumentUrl({
            url: doc.previewUrl,
            documentId: doc.id,
            autoActivate: true,
        });
        setInTabDocuments((current) => [...current, doc]);
        selectDocument(doc.id);
    };
    const closeTab = async(docId) => {
        const docMan = await getDocumentManager();

        if(!docMan) return;

        const doc = inTabDocuments.find((d) => d.id === docId);
        if (!doc) return;
        await docMan.closeDocument(docId);
        pageByDocRef.current.delete(docId);

        setInTabDocuments((current) =>
            current.filter(
                (d) => d.id !== docId
            )
        );

        if(selectedDocument?.id === docId){
            const remaining = inTabDocuments.filter(
                (d) => d.id !== docId
            );

            const nextDoc = remaining.length > 0 ? remaining[remaining.length - 1]
                : null;

            if(nextDoc) {
                await docMan.setActiveDocument(nextDoc.id);
                selectDocument(nextDoc.id);
            } else {
                selectDocument(undefined);
            }
        }
    };

    const changeActiveTab = async(docId) => {
        const docMan = await getDocumentManager();
        if(!docMan) return;

        const doc = inTabDocuments.find((d) => d.id === docId);
        await docMan.setActiveDocument(docId);
        selectDocument(docId);
    };

    const loadAllDocs = async () => {
        for (const doc of documents) {
            await addDocToTab(doc);
        }
    };
    const unloadAllDocs = async () => {
        for (const doc of [...inTabDocuments]) {
            await closeTab(doc.id);
        }
    };
    useEffect(() => {
        for (const id of [...pendingOpenRef.current]) {
            const doc = documents.find((d) => d.id === id);

            if (!doc) {
                pendingOpenRef.current.delete(id);
            } else if (doc.previewUrl) {
                pendingOpenRef.current.delete(id);
                addDocToTab(doc);
            } else if (doc.status === "FAILED") {
                pendingOpenRef.current.delete(id);
                setErr(`Couldn't convert "${doc.fileName}". Try uploading it again.`);
            }
        }
    }, [documents]);

    const openDocuments = async (ids, { replace = false } = {}) => {
        if (!ids?.length) return;
        if (!documents.length || !viewerReady) {
            pendingIdsRef.current = ids;
            return;
        }
        const docs = ids.map((id) => documents.find((d) => d.id === id)).filter(Boolean);

        if (replace) {
            for (const t of inTabDocuments.filter((t) => !ids.includes(t.id))) {
                await closeTab(t.id);
            }
        }
        for (const d of docs) {
            if (!inTabDocuments.some((t) => t.id === d.id)) await addDocToTab(d);
        }
        if (docs[0]?.previewUrl) await changeActiveTab(docs[0].id);
    };

    useEffect(() => {
        if (documents.length && viewerReady && pendingIdsRef.current.length) {
            const ids = pendingIdsRef.current;
            pendingIdsRef.current = [];
            openDocuments(ids, { replace: true });
        }
    }, [documents, viewerReady]);

    return (
        <ViewerContext.Provider value={{
            viewerRef, inTabDocuments,
            addDocToTab, closeTab, changeActiveTab,
            loadAllDocs, unloadAllDocs, openDocuments,
            err, setErr, setViewerReady,
            openSource, onLayoutReady,
            onPageChange, getActiveContext
        }}>
            {children}
        </ViewerContext.Provider>
    );
}

export const useViewer = () => useContext(ViewerContext);