
import { useState } from "react";
import { loginUser, registerUser } from "./api";
import { ArrowRight, FileText } from "lucide-react";

function Auth({ onLogin }) {
    const [isRegister, setIsRegister] = useState(false);

    const [name, setName] = useState("");
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");

    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    async function handleSubmit(event) {
        event.preventDefault();

        setLoading(true);
        setError("");

        try {
            if (isRegister) {
                await registerUser(name, email, password);
            }

            const result = await loginUser(email, password);

            onLogin(result.token);
        } catch (err) {
            setError(err.message || "Something went wrong.");
        } finally {
            setLoading(false);
        }
    }

    return (
        <main className="auth-page">
            <section className="auth-left">
                <div className="auth-brand">
                    <span className="auth-brand-mark">D.</span>
                    <span>DocMind</span>
                </div>

                <div className="auth-message">
                    <span className="eyebrow">YOUR PERSONAL ARCHIVE</span>

                    <h1>
                        A place for
                        <br />
                        everything
                        <br />
                        <em>important.</em>
                    </h1>

                    <p>
                        Keep your documents organised, accessible and
                        securely stored in one considered space.
                    </p>
                </div>

                <div className="auth-bottom">
                    <span>DOCMIND — A MORE CONSIDERED WAY TO KEEP.</span>
                    <span>EST. 2026</span>
                </div>
            </section>

            <section className="auth-right">
                <div className="auth-card">
                    <div className="auth-icon">
                        <FileText size={23} />
                    </div>

                    <span className="eyebrow">
            {isRegister ? "CREATE YOUR SPACE" : "WELCOME BACK"}
          </span>

                    <h2>
                        {isRegister ? "Create an account." : "Good to see you."}
                    </h2>

                    <p className="auth-description">
                        {isRegister
                            ? "Start building your personal document archive."
                            : "Sign in to return to your document archive."}
                    </p>

                    <form onSubmit={handleSubmit}>
                        {isRegister && (
                            <div className="auth-field">
                                <label htmlFor="name">FULL NAME</label>
                                <input
                                    id="name"
                                    type="text"
                                    placeholder="Your name"
                                    value={name}
                                    onChange={(e) => setName(e.target.value)}
                                    required
                                />
                            </div>
                        )}

                        <div className="auth-field">
                            <label htmlFor="email">EMAIL ADDRESS</label>
                            <input
                                id="email"
                                type="email"
                                placeholder="you@example.com"
                                value={email}
                                onChange={(e) => setEmail(e.target.value)}
                                required
                            />
                        </div>

                        <div className="auth-field">
                            <label htmlFor="password">PASSWORD</label>
                            <input
                                id="password"
                                type="password"
                                placeholder="Enter your password"
                                value={password}
                                onChange={(e) => setPassword(e.target.value)}
                                required
                                minLength={8}
                            />
                        </div>

                        {error && (
                            <div className="auth-error">
                                {error}
                            </div>
                        )}

                        <button
                            type="submit"
                            className="auth-submit"
                            disabled={loading}
                        >
                            {loading
                                ? "Please wait..."
                                : isRegister
                                    ? "Create account"
                                    : "Sign in"}

                            {!loading && <ArrowRight size={17} />}
                        </button>
                    </form>

                    <div className="auth-switch">
                        {isRegister
                            ? "Already have an account?"
                            : "New to DocMind?"}

                        <button
                            type="button"
                            onClick={() => {
                                setIsRegister(!isRegister);
                                setError("");
                            }}
                        >
                            {isRegister ? "Sign in" : "Create account"}
                        </button>
                    </div>
                </div>
            </section>
        </main>
    );
}

export default Auth;
