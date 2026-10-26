
package com.donorhealth.demo_health_assistant;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.Scanner;

public class PasswordGenerator {

    public static void main(String[] args) {

        Scanner scanner = new Scanner(System.in);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        System.out.print("Enter password to hash: ");
        String password = scanner.nextLine();

        String hash = encoder.encode(password);

        System.out.println("BCrypt Hash: " + hash);

        scanner.close();
    }
}
