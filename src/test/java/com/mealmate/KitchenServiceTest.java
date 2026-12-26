package com.mealmate;
import com.mealmate.repository.KitchenRepository;
import com.mealmate.service.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.security.access.AccessDeniedException;
class KitchenServiceTest {
    KitchenRepository repo; KitchenService kitchen;
    @BeforeEach void setup(){repo=mock(KitchenRepository.class);kitchen=new KitchenService(repo);}
    @Test void unknownBatchCannotBeModified(){when(repo.lockBatch(7,12)).thenReturn(null);assertThrows(NoSuchElementException.class,()->kitchen.useBatch(7,12,new BigDecimal("3")));verify(repo,never()).reduceBatch(anyInt(),anyInt(),any());verify(repo,never()).deleteBatch(anyInt(),anyInt());}
    @Test void useBatchOnlyTouchesAuthenticatedOwner(){when(repo.lockBatch(7,12)).thenReturn(new HashMap<>(Map.of("quantity",new BigDecimal("10"))));kitchen.useBatch(7,12,new BigDecimal("3"));verify(repo).reduceBatch(7,12,new BigDecimal("3"));}
    @Test void expiredBatchCannotBeUsed(){when(repo.lockBatch(7,12)).thenReturn(Map.of("quantity",new BigDecimal("10"),"expiry_date",LocalDate.now().minusDays(1)));assertThrows(IllegalArgumentException.class,()->kitchen.useBatch(7,12,new BigDecimal("3")));verify(repo,never()).reduceBatch(anyInt(),anyInt(),any());}
    @Test void otherUserCannotReadOrModifyList(){when(repo.list(7,99)).thenReturn(null);assertThrows(NoSuchElementException.class,()->kitchen.items(7,99));assertThrows(NoSuchElementException.class,()->kitchen.buy(7,99,1,null));verify(repo,never()).buy(anyInt(),anyInt(),any());}
    @Test void archivedListsCannotBeChanged(){when(repo.list(7,1)).thenReturn(Map.of("is_active",false));assertThrows(IllegalArgumentException.class,()->kitchen.addListItem(7,1,1,BigDecimal.ONE));verify(repo,never()).addListItem(anyInt(),anyInt(),any());}
    @Test void normalUserCannotDeactivateSharedRecipe(){assertThrows(AccessDeniedException.class,()->kitchen.deactivate(new UserAccount(7,"Name","user@example.test",2000,false),1));verify(repo,never()).deactivate(anyInt());}
    @Test void invalidMealDateRangeRejected(){assertThrows(IllegalArgumentException.class,()->kitchen.weekList(7,LocalDate.now(),LocalDate.now().plusDays(90)));verify(repo,never()).weekMissing(anyInt(),any(),any());}
    @Test void duplicateRecipeIngredientRejectedBeforeInsert(){assertThrows(IllegalArgumentException.class,()->kitchen.createRecipe("Recipe","Mix",2,BigDecimal.TEN,List.of(1,1),List.of(BigDecimal.ONE,BigDecimal.ONE)));verify(repo,never()).insertRecipe(any(),any(),anyInt(),any());}
    @Test void alreadyCookedPlanDoesNotDeductAgain(){when(repo.planMeal(7,1)).thenReturn(Map.of("is_cooked",true,"recipe_id",1,"servings",2));assertThrows(IllegalArgumentException.class,()->kitchen.cookMeal(7,1));verify(repo,never()).cook(anyInt(),anyInt(),anyInt(),anyBoolean(),any());}
    @Test void comparisonIncludesDeliveryOnlyOncePerStore(){when(repo.list(7,1)).thenReturn(Map.of("is_active",true));when(repo.listItems(1)).thenReturn(List.of(Map.of("purchased",false),Map.of("purchased",false)));when(repo.split(1)).thenReturn(List.of(Map.of("store_name","S","cost",2),Map.of("store_name","S","cost",3)));when(repo.stores()).thenReturn(List.of(Map.of("name","S","delivery_fee",1.5)));when(repo.byStore(1)).thenReturn(List.of());var result=kitchen.compare(7,1);assertEquals(6.5,result.get("splitTotal"));assertEquals(true,result.get("splitComplete"));}
    @Test void emptyMissingListCreatesNoList(){when(repo.recipe(1)).thenReturn(Map.of("recipe_id",1));when(repo.recipeMissing(7,1,2)).thenReturn(List.of());assertNull(kitchen.recipeList(7,1,2));verify(repo,never()).newList(anyInt());}
    @Test void weeklyListUsesGeneratedId(){var day=LocalDate.now();when(repo.weekMissing(7,day,day)).thenReturn(List.of(Map.of("ingredient_id",2,"missing",new BigDecimal("20.00"))));when(repo.newList(7)).thenReturn(42);assertEquals(42,kitchen.weekList(7,day,day));verify(repo).addListItem(42,2,new BigDecimal("20.00"));}
}
