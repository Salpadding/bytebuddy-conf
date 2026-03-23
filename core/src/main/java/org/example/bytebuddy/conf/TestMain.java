package org.example.bytebuddy.conf;

import lombok.SneakyThrows;

import java.net.ProxySelector;
import java.net.URI;

public class TestMain {
    @SneakyThrows
    public static void main(String[] args) {
        try {
            Object ret = ProxySelector.getDefault().select(URI.create("https://www.google.com"));
            System.out.println(ret);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
