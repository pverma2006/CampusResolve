package com.campusresolve.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@Entity
@Table(name = "departments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Department extends BaseTimestamps {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    /** Comma-separated synonyms used to map the Excel "Branch" column, e.g. "CS,COMPUTER SCIENCE". */
    @Column(length = 500)
    private String aliases;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    /** Normalised code, name and aliases - used to resolve an Excel Branch value to this department. */
    public Set<String> matchKeys() {
        Set<String> keys = new HashSet<>();
        keys.add(normalize(code));
        keys.add(normalize(name));
        if (aliases != null) {
            Arrays.stream(aliases.split(","))
                    .map(Department::normalize)
                    .filter(s -> !s.isEmpty())
                    .forEach(keys::add);
        }
        return keys;
    }

    /** Upper-case, trims, and collapses spaces and punctuation such as "&", ".", "-", "_" and "/". */
    public static String normalize(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("[\\s&.\\-_/]+", " ").trim().toUpperCase(Locale.ROOT);
    }
}
