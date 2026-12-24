import { BrowserRouter, Routes, Route } from "react-router-dom";
import Home from "./pages/Home";
import Register from "./pages/Register";
import UserSignup from "./pages/UserSignup";
import VerifyOtp from "./pages/VerifyOtp";
import RegistrationStatus from "./pages/RegistrationStatus";
import Login from "./pages/AdminLogin";
import AdminDashboard from "./pages/AdminDashboard";
import FarmerDashboard from "./pages/FarmerDashboard";
import BuyerShop from "./pages/BuyerShop";
import "./App.css";
import "./css/FarmerDashboard.css";
import "./css/Registration.css";

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/register" element={<Register />} />
        <Route path="/signup" element={<UserSignup />} />
        <Route path="/verify-otp" element={<VerifyOtp />} />
        <Route path="/registration-status" element={<RegistrationStatus />} />
        <Route path="/login" element={<Login />} />
        <Route path="/admin" element={<AdminDashboard />} />
        <Route path="/admin/request/:id" element={<AdminDashboard />} />
        <Route path="/dashboard" element={<FarmerDashboard />} />
        <Route path="/shop" element={<BuyerShop />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
