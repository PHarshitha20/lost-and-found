import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// This annotation creates the "/ProcessClaimServlet" URL endpoint
@WebServlet("/ProcessClaimServlet")
public class ProcessClaimServlet extends HttpServlet {
    
    // --- Database Configuration (Update these values) ---
    private static final String DB_URL = "jdbc:mysql://localhost:3306/your_college_lost_found_db";
    private static final String DB_USER = "db_username";
    private static final String DB_PASS = "db_password";

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {

        // 1. Get parameters from the HTML form 'name' attributes
        String fullName = request.getParameter("full_name");
        String collegeId = request.getParameter("college_id");
        String phone = request.getParameter("phone");
        String itemIdStr = request.getParameter("item_id");
        
        // This MUST match the 'name="verification_method"' attribute in your claim.html
        String verificationMethod = request.getParameter("verification_method"); 
        
        int itemId = -1;
        try {
            itemId = Integer.parseInt(itemIdStr);
        } catch (NumberFormatException e) {
            sendErrorResponse(response, "Invalid Item ID provided.");
            return;
        }
        
        int newPersonId = -1;
        Connection conn = null; 
        
        try {
            // 2. Establish Connection and Start Transaction
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS); 
            conn.setAutoCommit(false); // Start transaction

            // --- A. Insert the New Claimant (Claimants Table) ---
            String sqlInsertClaimant = "INSERT INTO Claimants (CollegeID, FullName) VALUES (?, ?)";
            try (PreparedStatement stmt = conn.prepareStatement(sqlInsertClaimant, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setString(1, collegeId);
                stmt.setString(2, fullName);
                stmt.executeUpdate();
                
                try (ResultSet rs = stmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        newPersonId = rs.getInt(1);
                    } else {
                        throw new SQLException("Failed to retrieve generated PersonID.");
                    }
                }
            }

            // --- B. Insert Contact Details (ClaimantContacts Table) ---
            String sqlInsertContact = "INSERT INTO ClaimantContacts (PersonID_FK, ContactType, ContactValue, IsPrimary) VALUES (?, ?, ?, ?)";
            try (PreparedStatement stmt = conn.prepareStatement(sqlInsertContact)) {
                stmt.setInt(1, newPersonId);
                stmt.setString(2, "Phone (Mobile)");
                stmt.setString(3, phone);
                stmt.setBoolean(4, true); 
                stmt.executeUpdate();
            }

            // --- C. Create Claim Transaction (Claims Table) ---
            String sqlInsertClaim = "INSERT INTO Claims (ItemID_FK, PersonID_FK, DateClaimed, IsReturned, ReturnDate, VerificationMethod) VALUES (?, ?, CURDATE(), TRUE, CURDATE(), ?)";
            try (PreparedStatement stmt = conn.prepareStatement(sqlInsertClaim)) {
                stmt.setInt(1, itemId);
                stmt.setInt(2, newPersonId);
                stmt.setString(3, verificationMethod); // Saving the verification proof
                stmt.executeUpdate();
            }

            // --- D. Update Item Status (FoundItems Table) ---
            String sqlUpdateItem = "UPDATE FoundItems SET Status = 'Returned' WHERE ItemID = ? AND Status = 'Found'";
            try (PreparedStatement stmt = conn.prepareStatement(sqlUpdateItem)) {
                stmt.setInt(1, itemId);
                int rowsAffected = stmt.executeUpdate();
                
                if (rowsAffected == 0) {
                    throw new SQLException("Item status could not be updated or item not found.");
                }
            }
            
            conn.commit(); // Commit all SQL changes
            sendSuccessResponse(response, itemId); // Redirect to the view page

        } catch (SQLException e) {
            log("Database Error during claim transaction:", e);
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException rollbackEx) { log("Rollback failed:", rollbackEx); }
            }
            sendErrorResponse(response, "A system error occurred during database storage: " + e.getMessage());
        } finally {
            if (conn != null) {
                try { conn.close(); } catch (SQLException closeEx) { log("Failed to close connection:", closeEx); }
            }
        }
    }

    // --- This method handles the REDIRECT after a successful save ---
    private void sendSuccessResponse(HttpServletResponse response, int itemId) throws IOException {
        
        // Construct the URL for the view page, passing the item_id
        String redirectURL = "claim_details_view.html?item_id=" + itemId;
        
        response.setStatus(HttpServletResponse.SC_SEE_OTHER); 
        response.sendRedirect(redirectURL); 
    }

    // --- This method handles any errors ---
    private void sendErrorResponse(HttpServletResponse response, String message) throws IOException {
        response.setContentType("text/html");
        response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        response.getWriter().println("<h1>Claim Processing Failed</h1>");
        response.getWriter().println("<p>" + message + "</p>");
        response.getWriter().println("<p><a href='javascript:history.back()'>Go Back</a></p>");
    }
}