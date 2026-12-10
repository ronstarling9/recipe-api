package com.rgs.recipeapi.controller;

import com.rgs.recipeapi.entity.Author;
import com.rgs.recipeapi.entity.Recipe;
import com.rgs.recipeapi.repository.AuthorRepository;
import com.rgs.recipeapi.repository.IngredientRepository;
import com.rgs.recipeapi.repository.RecipeRepository;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RecipeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecipeRepository recipeRepository;

    @Autowired
    private AuthorRepository authorRepository;

    @Autowired
    private IngredientRepository ingredientRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Author testAuthor;

    @BeforeEach
    void setUp() {
        ingredientRepository.deleteAll();
        recipeRepository.deleteAll();
        authorRepository.deleteAll();

        testAuthor = new Author();
        testAuthor.setName("Test Author");
        testAuthor = authorRepository.save(testAuthor);
    }

    @Test
    void shouldCreateRecipe() throws Exception {
        Recipe recipe = new Recipe();
        recipe.setTitle("Chocolate Cake");
        recipe.setDescription("Rich chocolate cake");
        recipe.setInstructions("Mix and bake.");
        recipe.setAuthor(testAuthor);

        mockMvc.perform(post("/recipes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(recipe)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Chocolate Cake"));
    }

    @Test
    void shouldGetAllRecipes() throws Exception {
        Recipe recipe = new Recipe();
        recipe.setTitle("Apple Pie");
        recipe.setAuthor(testAuthor);
        recipeRepository.save(recipe);

        mockMvc.perform(get("/recipes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Apple Pie"));
    }

    private void createRecipes(int count) {
        for (int i = 1; i <= count; i++) {
            Recipe recipe = new Recipe();
            recipe.setTitle(String.format("Recipe %03d", i));
            recipe.setAuthor(testAuthor);
            recipeRepository.save(recipe);
        }
    }

    @Test
    void shouldApplyDefaultPagingAndSortById() throws Exception {
        createRecipes(25);

        mockMvc.perform(get("/recipes"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "25"))
                .andExpect(header().string("X-Total-Pages", "2"))
                .andExpect(jsonPath("$.length()").value(20))
                .andExpect(jsonPath("$[0].title").value("Recipe 001"))
                .andExpect(jsonPath("$[19].title").value("Recipe 020"));
    }

    @Test
    void shouldReturnRequestedPage() throws Exception {
        createRecipes(12);

        mockMvc.perform(get("/recipes").param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "12"))
                .andExpect(header().string("X-Total-Pages", "3"))
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].title").value("Recipe 006"))
                .andExpect(jsonPath("$[4].title").value("Recipe 010"));
    }

    @Test
    void shouldReturnEmptyArrayForPageBeyondEnd() throws Exception {
        createRecipes(3);

        mockMvc.perform(get("/recipes").param("page", "5"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "3"))
                .andExpect(header().string("X-Total-Pages", "1"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void shouldSortByTitleDescending() throws Exception {
        createRecipes(3);

        mockMvc.perform(get("/recipes").param("sort", "title,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Recipe 003"))
                .andExpect(jsonPath("$[2].title").value("Recipe 001"));
    }

    @Test
    void shouldSortByIdDescending() throws Exception {
        createRecipes(3);

        mockMvc.perform(get("/recipes").param("sort", "id,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Recipe 003"))
                .andExpect(jsonPath("$[2].title").value("Recipe 001"));
    }

    @Test
    void shouldCapPageSizeAt100() throws Exception {
        createRecipes(105);

        mockMvc.perform(get("/recipes").param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "105"))
                .andExpect(header().string("X-Total-Pages", "2"))
                .andExpect(jsonPath("$.length()").value(100));
    }

    @Test
    void shouldRejectUnknownSortField() throws Exception {
        mockMvc.perform(get("/recipes").param("sort", "author"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNestedSortField() throws Exception {
        mockMvc.perform(get("/recipes").param("sort", "author.name,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidSortDirection() throws Exception {
        mockMvc.perform(get("/recipes").param("sort", "title,sideways"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNegativePage() throws Exception {
        mockMvc.perform(get("/recipes").param("page", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNonNumericPage() throws Exception {
        mockMvc.perform(get("/recipes").param("page", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldGetRecipeById() throws Exception {
        Recipe recipe = new Recipe();
        recipe.setTitle("Pavlova");
        recipe.setAuthor(testAuthor);
        recipe = recipeRepository.save(recipe);

        mockMvc.perform(get("/recipes/" + recipe.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Pavlova"));
    }

    @Test
    void shouldUpdateRecipe() throws Exception {
        Recipe recipe = new Recipe();
        recipe.setTitle("Old Title");
        recipe.setAuthor(testAuthor);
        recipe = recipeRepository.save(recipe);

        recipe.setTitle("New Title");

        mockMvc.perform(put("/recipes/" + recipe.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(recipe)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New Title"));
    }

    @Test
    void shouldDeleteRecipe() throws Exception {
        Recipe recipe = new Recipe();
        recipe.setTitle("To Delete");
        recipe.setAuthor(testAuthor);
        recipe = recipeRepository.save(recipe);

        mockMvc.perform(delete("/recipes/" + recipe.getId()))
                .andExpect(status().isNoContent());
    }
}
