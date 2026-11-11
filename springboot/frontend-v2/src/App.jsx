import { BrowserRouter, Routes, Route } from "react-router-dom";
import Home from "./pages/Home";
import Register from "./pages/Register";
import VerifyOtp from "./pages/VerifyOtp";
import RegistrationStatus from "./pages/RegistrationStatus";
import Login from "./pages/AdminLogin";
import AdminDashboard from "./pages/AdminDashboard";
import AdminRequestDetail from "./pages/AdminRequestDetail";
import "./App.css";

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/register" element={<Register />} />
        <Route path="/verify-otp" element={<VerifyOtp />} />
        <Route path="/registration-status" element={<RegistrationStatus />} />
        <Route path="/login" element={<Login />} />
        <Route path="/admin" element={<AdminDashboard />} />
        <Route path="/admin/request/:id" element={<AdminRequestDetail />} />
        <Route path="/dashboard" element={<div className="form-page"><h2>Dashboard</h2><p>Welcome! You are logged in.</p></div>} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
