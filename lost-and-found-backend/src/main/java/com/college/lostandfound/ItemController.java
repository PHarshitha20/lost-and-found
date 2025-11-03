package com.college.lostandfound;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired; // <-- ADD THIS IMPORT
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@CrossOrigin(origins = "*") // Allows the frontend to call the API
public class ItemController {

    @Autowired
    private ItemRepository itemRepository;

    /**
     * This method runs when the frontend requests GET /api/items
     */
    @GetMapping("/api/items")
    public List<Item> getAllItems() {
        return itemRepository.findAll();
    }

    /**
     * This method runs when your form POSTS data to /api/items
     */
    @PostMapping("/api/items")
    public Item createItem(@RequestBody Item item) {
        System.out.println("Received new item to save: " + item.getItemName());
        return itemRepository.save(item);
    }

    /**
     * This method runs when a DELETE request is sent to /api/items/{id}
     */
    @DeleteMapping("/api/items/{id}")
    public ResponseEntity<Void> deleteItem(@PathVariable Long id) {
        try {
            if (itemRepository.existsById(id)) {
                itemRepository.deleteById(id);
                System.out.println("Deleted item with ID: " + id);
                return ResponseEntity.ok().build(); // Sends a "200 OK"
            } else {
                return ResponseEntity.notFound().build(); // Sends a "404 Not Found"
            }
        } catch (Exception e) {
            System.err.println("Error deleting item with ID: " + id);
            return ResponseEntity.internalServerError().build(); // Sends a "500 Error"
        }
    }

}