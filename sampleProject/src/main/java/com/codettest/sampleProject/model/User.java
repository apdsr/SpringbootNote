package com.codettest.sampleProject.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class User {
    @JsonProperty("user_name")
    private String userName;
    private String emailId;

    private Order order;

    public User(String userName, String emailId, Order order) {
        this.userName = userName;
        this.emailId = emailId;
        this.order = order;
    }

    //constructor injection
    @Autowired
    public User(Order order){
        this.order=order;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getEmailId() {
        return emailId;
    }

    public void setEmailId(String emailId) {
        this.emailId = emailId;
    }
}
