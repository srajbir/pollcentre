package com.pollcentre.servlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.servlet.ServletException;
import java.io.IOException;


@WebServlet("/logout")
public class LogoutServlet extends HttpServlet {
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // === Allow Android app access ===
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type");
        
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        // === JSON response type ===
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        // === Send success response ===
        String jsonResponse = "{\"status\":\"success\",\"message\":\"Logged out successfully\"}";
        response.getWriter().write(jsonResponse);
    }
}
