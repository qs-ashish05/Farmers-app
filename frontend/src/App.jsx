import { NavLink, Route, Routes, useNavigate } from "react-router-dom";
import { useAuth } from "./auth.jsx";
import Home from "./pages/Home.jsx";
import FarmerRegister from "./pages/FarmerRegister.jsx";
import FarmerLogin from "./pages/FarmerLogin.jsx";
import RegistrationStatus from "./pages/RegistrationStatus.jsx";
import AdminLogin from "./pages/AdminLogin.jsx";
import AdminDesk from "./pages/AdminDesk.jsx";
import FarmerDesk from "./pages/FarmerDesk.jsx";
import BuyerAuth from "./pages/BuyerAuth.jsx";
import Market from "./pages/Market.jsx";

function Layout({ children }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  return (
    <div className="shell">
      <nav className="nav">
        <NavLink to="/" className="brand">
          <span className="brand-mark">ख</span>
          Kisan Haat
        </NavLink>
        <div className="nav-links">
          <NavLink to="/market">Mandi</NavLink>
          <NavLink to="/register">Farmer register</NavLink>
          <NavLink to="/login">Farmer login</NavLink>
          <NavLink to="/buy">Buyers</NavLink>
          <NavLink to="/admin">Admin</NavLink>
          {user ? (
            <>
              <span>Hi, {user.name.split(" ")[0]}</span>
              <button
                className="btn ghost"
                onClick={() => {
                  logout();
                  navigate("/");
                }}
              >
                Log out
              </button>
            </>
          ) : null}
        </div>
      </nav>
      {children}
      <footer className="footer">
        India-only marketplace · SIH 2026 PSID 26033 · Prices in ₹ · PIN codes from India Post
      </footer>
    </div>
  );
}

export default function App() {
  return (
    <Layout>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/register" element={<FarmerRegister />} />
        <Route path="/register/:requestId" element={<FarmerRegister />} />
        <Route path="/status/:requestId" element={<RegistrationStatus />} />
        <Route path="/login" element={<FarmerLogin />} />
        <Route path="/farmer" element={<FarmerDesk />} />
        <Route path="/buy" element={<BuyerAuth />} />
        <Route path="/market" element={<Market />} />
        <Route path="/admin/login" element={<AdminLogin />} />
        <Route path="/admin" element={<AdminDesk />} />
      </Routes>
    </Layout>
  );
}
