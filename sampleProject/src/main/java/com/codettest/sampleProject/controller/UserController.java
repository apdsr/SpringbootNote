package com.codettest.sampleProject.controller;

import com.codettest.sampleProject.model.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/")
public class UserController {

    @Autowired
    User user;

    @GetMapping(path = "/fetchUser")
    public String getUserDetails(@RequestParam(value = "firstName") String firstName,
                                 @RequestParam(value = "lastName", required = false) String lastName ){

        return "User is : "+firstName+" "+ lastName;
    }

    @GetMapping(path ="fetchUser/{id}")
    public String getUserId(@PathVariable(value = "id") String empId){

        return "EMP"+empId;
    }

    @PostMapping(path = "/saveUser")
    public ResponseEntity<User> saveUserDetails(@RequestBody User user){

        String outPut = "User created: "+user.getUserName()+" "+user.getEmailId();

        return ResponseEntity.status(HttpStatus.OK).body(user);
    }

}
