package org.example.backend.validation;

import org.example.backend.model.User;

import java.time.LocalDate;
import java.time.Period;

public class UserValidation {
    public static boolean IsUserValid(User user)
    {
        System.out.println("Verifing the user age");
        System.out.println(user.getBirthDate());
        return Period.between(user.getBirthDate(), LocalDate.now()).getYears()>18;
    }
}
