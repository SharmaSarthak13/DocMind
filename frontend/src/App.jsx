
import { useEffect, useRef, useState } from "react";
import {
  Archive,
  ArrowDownToLine,
  ArrowRight,
  Bell,
  Check,
  ChevronDown,
    Eye,
  File,
  FileText,
  FileType,
  Folder,
  Home,
  Layers3,
  LogOut,
  MoreHorizontal,
  Plus,
  Search,
  Settings,
  ShieldCheck,
  Trash2,
  Upload,
  X,
} from "lucide-react";
import "./App.css";
import Auth from "./Auth";

import {
  getDocuments,
  uploadDocument,
  deleteDocument as deleteDocumentApi,
  downloadDocument,
  previewDocument
} from "./api";

function formatFileSize(bytes) {
  if (bytes < 1024) return `${bytes} B`;

  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }

  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function formatUploadedDate(dateValue) {
  if (!dateValue) return "Unknown";

  const date = new Date(dateValue);

  if (Number.isNaN(date.getTime())) return "Unknown";

  const today = new Date();
  const yesterday = new Date();
  yesterday.setDate(today.getDate() - 1);

  if (date.toDateString() === today.toDateString()) return "Today";
  if (date.toDateString() === yesterday.toDateString()) return "Yesterday";

  return date.toLocaleDateString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

function mapBackendDocument(doc) {
  const extension = doc.fileName.split(".").pop().toLowerCase();

  return {
    id: doc.id,
    name: doc.fileName,
    type: extension.toUpperCase(),
    size: formatFileSize(doc.fileSize),
    date: formatUploadedDate(doc.uploadedAt),
    category: "Personal archive",
    color: extension,
  };
}


function App() {
  const [documents, setDocuments] = useState([]);
  const [documentsLoading, setDocumentsLoading] = useState(true);
  const [documentError, setDocumentError] = useState("");
  const [activePage, setActivePage] = useState("Dashboard");
  const [search, setSearch] = useState("");
  const [selectedFile, setSelectedFile] = useState(null);
  const [showUpload, setShowUpload] = useState(false);
  const [menuId, setMenuId] = useState(null);
  const fileInputRef = useRef(null);
  const [token, setToken] = useState(
      () => sessionStorage.getItem("docmind_token")
  );
  const [previewDocumentData, setPreviewDocumentData] = useState(null);
  const [previewUrl, setPreviewUrl] = useState("");
  const [previewLoading, setPreviewLoading] = useState(false);
  const [previewError, setPreviewError] = useState("");

  async function loadDocuments() {
    if (!token) return;

    try {
      setDocumentsLoading(true);
      setDocumentError("");

      const data = await getDocuments(token);

      setDocuments(data.map(mapBackendDocument));
    } catch (error) {
      setDocumentError(error.message);
    } finally {
      setDocumentsLoading(false);
    }
  }

  useEffect(() => {
    if (token) {
      loadDocuments();
    } else {
      setDocuments([]);
      setDocumentsLoading(false);
    }
  }, [token]);

  function handleLogin(receivedToken) {
    sessionStorage.setItem("docmind_token", receivedToken);
    setToken(receivedToken);
  }
  function handleLogout() {
    sessionStorage.removeItem("docmind_token");

    setToken(null);
    setDocuments([]);
    setDocumentError("");
    setSearch("");
    setSelectedFile(null);
    setShowUpload(false);
    setMenuId(null);
    setActivePage("Dashboard");
  }
  useEffect(() => {
    function handleUnauthorized() {
      handleLogout();
    }

    window.addEventListener(
        "docmind:unauthorized",
        handleUnauthorized
    );

    return () => {
      window.removeEventListener(
          "docmind:unauthorized",
          handleUnauthorized
      );
    };
  }, []);

  // Automatically logout when the JWT expires.
  useEffect(() => {
    if (!token) return;

    let timeoutId;

    try {
      const payloadPart = token.split(".")[1];

      if (!payloadPart) return;

      // Convert JWT's Base64URL payload into regular Base64.
      const normalizedPayload = payloadPart
          .replace(/-/g, "+")
          .replace(/_/g, "/");

      const paddedPayload = normalizedPayload.padEnd(
          Math.ceil(normalizedPayload.length / 4) * 4,
          "="
      );

      const payload = JSON.parse(
          window.atob(paddedPayload)
      );

      if (typeof payload.exp !== "number") return;

      // JWT exp is measured in seconds.
      const remainingTime = payload.exp * 1000 - Date.now();

      if (remainingTime <= 0) {
        window.dispatchEvent(
            new Event("docmind:unauthorized")
        );
      } else {
        timeoutId = window.setTimeout(() => {
          window.dispatchEvent(
              new Event("docmind:unauthorized")
          );
        }, remainingTime);
      }
    } catch {
      // The backend will handle invalid tokens through HTTP 401.
    }

    return () => {
      if (timeoutId) {
        window.clearTimeout(timeoutId);
      }
    };
  }, [token]);

  const filteredDocuments = documents.filter((doc) =>
      doc.name.toLowerCase().includes(search.toLowerCase())
  );

  const handleFile = (event) => {
    const file = event.target.files?.[0];
    if (!file) return;

    const extension = file.name.split(".").pop().toLowerCase();
    const allowed = ["pdf", "docx", "txt"];

    if (!allowed.includes(extension)) {
      alert("Please select a PDF, DOCX, or TXT file.");
      event.target.value = "";
      return;
    }

    setSelectedFile(file);
    setShowUpload(true);
    event.target.value = "";
  };

  const [uploading, setUploading] = useState(false);

  const handleUpload = async () => {
    if (!selectedFile) return;

    try {
      setUploading(true);
      setDocumentError("");

      await uploadDocument(selectedFile, token);

      await loadDocuments();

      setSelectedFile(null);
      setShowUpload(false);
    } catch (error) {
      setDocumentError(error.message);
    } finally {
      setUploading(false);
    }
  };

  const deleteDocument = async (id) => {
    try {
      setDocumentError("");

      await deleteDocumentApi(id, token);

      setDocuments((current) =>
          current.filter((doc) => doc.id !== id)
      );

      setMenuId(null);
    } catch (error) {
      setDocumentError(error.message);
    }
  };

  const handleDownload = async (id) => {
    try {
      setDocumentError("");

      await downloadDocument(id, token);

      setMenuId(null);
    } catch (error) {
      alert(`Download failed: ${error.message}`);
    }
  };


  const handlePreview = async (doc) => {
    try {
      setPreviewLoading(true);
      setPreviewError("");
      setPreviewDocumentData(doc);
      setMenuId(null);

      const blob = await previewDocument(doc.id, token);
      const url = window.URL.createObjectURL(blob);

      setPreviewUrl(url);
    } catch (error) {
      setPreviewError(error.message);
    } finally {
      setPreviewLoading(false);
    }
  };

  const closePreview = () => {
    if (previewUrl) {
      window.URL.revokeObjectURL(previewUrl);
    }

    setPreviewUrl("");
    setPreviewDocumentData(null);
    setPreviewError("");
  };


  const openUpload = () => fileInputRef.current?.click();

  const navItems = [
    { label: "Dashboard", icon: Home },
    { label: "My Documents", icon: Folder },
    { label: "Upload", icon: Upload },
    { label: "Settings", icon: Settings },
  ];

  const visibleDocuments =
      activePage === "Dashboard" ? filteredDocuments : filteredDocuments;

  if (!token) {
    return <Auth onLogin={handleLogin} />;
  }

  return (
      <div className="app-shell">
        <aside className="sidebar">
          <div className="brand">
            <div className="brand-mark">D.</div>
            <span>DocMind</span>
          </div>

          <div className="sidebar-label">WORKSPACE</div>

          <nav className="navigation">
            {navItems.map(({ label, icon: Icon }) => (
                <button
                    key={label}
                    className={`nav-item ${activePage === label ? "active" : ""}`}
                    onClick={() =>
                        label === "Upload" ? openUpload() : setActivePage(label)
                    }
                >
                  <Icon size={18} strokeWidth={1.7} />
                  <span>{label}</span>
                  {label === "My Documents" && (
                      <span className="nav-count">{documents.length}</span>
                  )}
                </button>
            ))}
          </nav>

          <div className="sidebar-bottom">
            <div className="storage-card">
              <div className="storage-heading">
                <span>YOUR ARCHIVE</span>
                <Archive size={15} />
              </div>
              <div className="storage-value">12 MB <span>of 1 GB</span></div>
              <div className="storage-track">
                <div className="storage-fill" />
              </div>
              <p>Your documents, safely kept.</p>
            </div>

            <div className="profile">
              <div className="avatar">S</div>

              <div className="profile-info">
                <strong>Workspace</strong>
                <span>Personal archive</span>
              </div>

              <button
                  className="logout-button"
                  onClick={handleLogout}
                  title="Logout"
                  aria-label="Logout"
              >
                <LogOut size={18} />
              </button>
            </div>
          </div>
        </aside>

        <main className="main-area">
          <header className="topbar">
            <div className="breadcrumb">
              <span>WORKSPACE</span>
              <span className="breadcrumb-slash">/</span>
              <strong>{activePage.toUpperCase()}</strong>
            </div>

            <div className="topbar-actions">
              <label className="search-box">
                <Search size={17} />
                <input
                    value={search}
                    onChange={(event) => setSearch(event.target.value)}
                    placeholder="Search your archive..."
                />
                {search && (
                    <button onClick={() => setSearch("")} aria-label="Clear search">
                      <X size={15} />
                    </button>
                )}
              </label>
              <button className="icon-button" aria-label="Notifications">
                <Bell size={19} />
              </button>
              <div className="top-avatar">S</div>
            </div>
          </header>

          <div className="page-content">
            {activePage === "Settings" ? (
                <section className="settings-page">
                  <span className="eyebrow">PREFERENCES / 004</span>
                  <h1>Make this space <em>yours.</em></h1>
                  <p className="section-description">
                    Your workspace preferences will live here.
                  </p>
                  <div className="settings-panel">
                    <ShieldCheck size={22} />
                    <div>
                      <strong>Account and security</strong>
                      <p>Authentication and account settings will be connected here.</p>
                    </div>
                  </div>
                </section>
            ) : (
                <>
                  <section className="hero">
                    <div className="hero-copy">
                  <span className="eyebrow">
                    {activePage === "Dashboard"
                        ? "YOUR DOCUMENT ARCHIVE / 001"
                        : "THE COLLECTION / 002"}
                  </span>

                      <h1>
                        {activePage === "Dashboard" ? (
                            <>Everything you keep,<br /><em>within reach.</em></>
                        ) : (
                            <>A home for every<br /><em>important file.</em></>
                        )}
                      </h1>

                      <p className="hero-description">
                        A considered space for your documents, research and knowledge.
                      </p>

                      <button className="primary-button" onClick={openUpload}>
                        <Plus size={17} />
                        Add a document
                        <ArrowRight size={16} />
                      </button>
                    </div>

                    <div className="hero-art" aria-label="Abstract architectural artwork">
                      <div className="art-sun" />
                      <div className="art-arch">
                        <div className="art-inner" />
                      </div>
                      <div className="art-caption">FIG. 01 — THE ARCHIVE</div>
                      <span className="art-number">01</span>
                    </div>
                  </section>

                  <section className="overview">
                    <div className="overview-heading">
                      <span className="eyebrow">AT A GLANCE</span>
                      <span className="overview-note">A little order goes a long way.</span>
                    </div>

                    <div className="stats-grid">
                      <div className="stat-item">
                        <span className="stat-label">DOCUMENTS STORED</span>
                        <div className="stat-bottom">
                          <strong>{String(documents.length).padStart(2, "0")}</strong>
                          <FileText size={22} />
                        </div>
                      </div>
                      <div className="stat-item">
                        <span className="stat-label">FILE FORMATS</span>
                        <div className="stat-bottom">
                          <strong>
                            {new Set(documents.map((doc) => doc.type)).size
                                .toString()
                                .padStart(2, "0")}
                          </strong>
                          <Layers3 size={22} />
                        </div>
                      </div>
                      <div className="stat-item">
                        <span className="stat-label">ARCHIVE STATUS</span>
                        <div className="stat-bottom">
                          <strong className="status-word">In order</strong>
                          <Check size={22} />
                        </div>
                      </div>
                    </div>
                  </section>

                  <section className="documents-section">
                    <div className="section-heading">
                      <div>
                        <span className="eyebrow">YOUR COLLECTION</span>
                        <h2>
                          {activePage === "Dashboard" ? "Recently kept" : "All documents"}
                          <span className="heading-period">.</span>
                        </h2>
                      </div>
                      <button
                          className="text-button"
                          onClick={() => setActivePage("My Documents")}
                      >
                        View collection <ArrowRight size={16} />
                      </button>
                    </div>

                    <div className="document-table">
                      <div className="table-header">
                        <span>NAME</span>
                        <span>FORMAT</span>
                        <span>SIZE</span>
                        <span>ADDED</span>
                        <span />
                      </div>

                      {documentsLoading ? (
                          <div className="empty-state">
                            <strong>Loading your documents...</strong>
                          </div>
                      ) : documentError ? (
                          <div className="empty-state">
                            <strong>Unable to load documents</strong>
                            <p>{documentError}</p>
                          </div>
                      ) : visibleDocuments.length === 0 ? (
                          <div className="empty-state">
                            <Folder size={28} />
                            <strong>No documents found</strong>
                            <p>Try another search or add a document to your archive.</p>
                          </div>
                      ) : (
                          visibleDocuments.map((doc) => (
                              <div className="document-row" key={doc.id}>
                                <div className="document-name">
                                  <div className={`file-icon ${doc.color}`}>
                                    {doc.type === "PDF" ? (
                                        <FileType size={19} />
                                    ) : (
                                        <File size={19} />
                                    )}
                                  </div>
                                  <div>
                                    <strong>{doc.name}</strong>
                                    <span>{doc.category}</span>
                                  </div>
                                </div>
                                <span className={`file-tag ${doc.color}`}>{doc.type}</span>
                                <span className="table-muted">{doc.size}</span>
                                <span className="table-muted">{doc.date}</span>
                                <div className="row-menu-wrap">
                                  <button
                                      className="row-menu"
                                      onClick={() =>
                                          setMenuId(menuId === doc.id ? null : doc.id)
                                      }
                                      aria-label={`Options for ${doc.name}`}
                                  >
                                    <MoreHorizontal size={19} />
                                  </button>
                                  {menuId === doc.id && (
                                      <div className="dropdown-menu">
                                        <button
                                            onClick={() => handlePreview(doc)}
                                            disabled={doc.type !== "PDF"}
                                        >
                                          <Eye size={15} /> Preview document
                                        </button>
                                        <button onClick={() => handleDownload(doc.id)}>
                                          <ArrowDownToLine size={15} /> Download document
                                        </button>

                                        <button onClick={() => deleteDocument(doc.id)}>
                                          <Trash2 size={15} /> Delete document
                                        </button>
                                      </div>
                                  )}
                                </div>
                              </div>
                          ))
                      )}
                    </div>
                    <p className="table-footnote">
                      Showing {visibleDocuments.length} of {documents.length} documents
                      <span>•</span> Stored in your personal archive
                    </p>
                  </section>

                  <footer className="page-footer">
                    <span>DOCMIND — A MORE CONSIDERED WAY TO KEEP.</span>
                    <span>EST. 2026</span>
                  </footer>
                </>
            )}
          </div>
        </main>

        <input
            ref={fileInputRef}
            type="file"
            accept=".pdf,.docx,.txt"
            hidden
            onChange={handleFile}
        />

        {showUpload && (
            <div className="modal-backdrop" onClick={() => setShowUpload(false)}>
              <div className="upload-modal" onClick={(event) => event.stopPropagation()}>
                <button
                    className="modal-close"
                    onClick={() => setShowUpload(false)}
                    aria-label="Close upload dialog"
                >
                  <X size={19} />
                </button>
                <div className="modal-icon"><Upload size={23} /></div>
                <span className="eyebrow">ADD TO YOUR ARCHIVE</span>
                <h2>A new addition<span>.</span></h2>
                <p className="modal-description">
                  Your selected document will be securely stored in your personal archive.                </p>
                {selectedFile && (
                    <div className="selected-file">
                      <FileText size={21} />
                      <div>
                        <strong>{selectedFile.name}</strong>
                        <span>{(selectedFile.size / 1024).toFixed(1)} KB</span>
                      </div>
                    </div>
                )}
                <button
                    className="primary-button modal-submit"
                    onClick={handleUpload}
                    disabled={uploading || !selectedFile}
                >
                  {uploading ? "Uploading..." : "Add to archive"}
                  {!uploading && <ArrowRight size={16} />}
                </button>
                <p className="modal-note">Your documents are stored securely in your personal archive.</p>
              </div>
            </div>
        )}


        {previewDocumentData && (
            <div className="preview-backdrop" onClick={closePreview}>
              <div
                  className="preview-modal"
                  onClick={(event) => event.stopPropagation()}
              >
                <div className="preview-header">
                  <div className="preview-title">
                    <FileType size={21} />
                    <div>
                      <strong>{previewDocumentData.name}</strong>
                      <span>DOCUMENT PREVIEW</span>
                    </div>
                  </div>

                  <div className="preview-actions">
                    <button
                        className="preview-download"
                        onClick={() =>
                            handleDownload(previewDocumentData.id)
                        }
                    >
                      <ArrowDownToLine size={16} />
                      Download
                    </button>

                    <button
                        className="preview-close"
                        onClick={closePreview}
                        aria-label="Close preview"
                    >
                      <X size={20} />
                    </button>
                  </div>
                </div>

                <div className="preview-body">
                  {previewLoading ? (
                      <div className="preview-message">
                        Loading your document...
                      </div>
                  ) : previewError ? (
                      <div className="preview-message">
                        <strong>Unable to preview document</strong>
                        <p>{previewError}</p>
                      </div>
                  ) : previewUrl ? (
                      <iframe
                          src={previewUrl}
                          title={previewDocumentData.name}
                          className="pdf-frame"
                      />
                  ) : null}
                </div>
              </div>
            </div>
        )}

      </div>
  );
}

export default App;
