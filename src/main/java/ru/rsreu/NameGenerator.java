package ru.rsreu;

import java.util.Random;

public class NameGenerator {
    private final Random rnd = new Random();
    public String genName() {
        String chars = "abcdefghijklmnopqrstuvwxyz";
        int len = 2 + rnd.nextInt(3);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) sb.append(chars.charAt(rnd.nextInt(chars.length())));
        sb.append(rnd.nextInt(90) + 10);
        return sb.toString();
    }
}
