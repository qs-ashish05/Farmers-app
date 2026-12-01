import { Link } from "react-router-dom";

const Home = () => {
  return (
    <div className="home">
      <h1>Farmers Registration Portal</h1>
      <div className="home-buttons">
        <Link to="/register" className="btn btn-primary">
          New Registration
        </Link>
        <Link to="/signup" className="btn btn-secondary">
          User Sign Up
        </Link>
        <Link to="/login" className="btn btn-secondary">
          Login
        </Link>
        <Link to="/registration-status" className="btn btn-primary">
          Check Registration Status
        </Link>
      </div>
    </div>
  );
};

export default Home;
