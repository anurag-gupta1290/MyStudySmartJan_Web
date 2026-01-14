package com.example.login_app.controller;

import com.example.login_app.entity.Note;
import com.example.login_app.entity.User;
import com.example.login_app.repository.UserRepository;
import com.example.login_app.service.NoteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notes")
public class NoteController {

    @Autowired
    private NoteService noteService;

    @Autowired
    private UserRepository userRepository;

    // Helper method: Logged-in user nikalne ke liye
    private User getAuthenticatedUser(Principal principal) {
        String email = principal.getName();
        // findByEmail agar Optional return kar raha hai toh orElseThrow lagayein
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found with email: " + email));
    }

    // ✅ GET: Sirf wahi notes milenge jo logged-in user ke hain
    @GetMapping
    public ResponseEntity<List<Note>> getUserNotes(Principal principal) {
        User user = getAuthenticatedUser(principal);
        List<Note> notes = noteService.getNotesByUserId(user.getId());
        return ResponseEntity.ok(notes);
    }

    // ✅ POST: Naya note save karte waqt ID security context se li jayegi
    @PostMapping
    public ResponseEntity<Note> createNote(@RequestBody Map<String, Object> payload, Principal principal) {
        User user = getAuthenticatedUser(principal);

        String title = (String) payload.get("title");
        String content = (String) payload.get("content");

        Note savedNote = noteService.saveNoteWithUserId(title, content, user.getId());
        return ResponseEntity.ok(savedNote);
    }

    // ✅ DELETE: Security check ke saath delete
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteNote(@PathVariable Long id, Principal principal) {
        User user = getAuthenticatedUser(principal);

        try {
            noteService.deleteNoteSecurely(id, user.getId());
            return ResponseEntity.ok("Note deleted successfully");
        } catch (RuntimeException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        }
    }
}