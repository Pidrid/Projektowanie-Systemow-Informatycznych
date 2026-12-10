package pl.pizzaflow.client.menu;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import pl.pizzaflow.client.user.Account;
import pl.pizzaflow.client.user.AccountRepository;
import pl.pizzaflow.client.user.User;
import pl.pizzaflow.client.user.UserRepository;
import pl.pizzaflow.client.user.UserRole;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class MenuSeeder implements ApplicationRunner {

    private final MenuItemRepository menuItemRepository;
    private final AddonRepository addonRepository;
    private final CouponRepository couponRepository;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;

    public MenuSeeder(
            MenuItemRepository menuItemRepository,
            AddonRepository addonRepository,
            CouponRepository couponRepository,
            UserRepository userRepository,
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder) {
        this.menuItemRepository = menuItemRepository;
        this.addonRepository = addonRepository;
        this.couponRepository = couponRepository;
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedMenu();
        seedAddons();
        seedCoupons();
        seedAccounts();
    }

    private void seedMenu() {
        if (menuItemRepository.count() > 0) {
            return;
        }

        menuItemRepository.saveAll(List.of(
                new MenuItem("Margherita", MenuCategory.PIZZA, "pomidor, mozzarella, bazylia", amount("32.00"), true),
                new MenuItem("Pepperoni", MenuCategory.PIZZA, "pomidor, mozzarella, pepperoni", amount("39.00"), true),
                new MenuItem("Capricciosa", MenuCategory.PIZZA, "pomidor, mozzarella, szynka, pieczarki", amount("42.00"), true),
                new MenuItem("Garden", MenuCategory.PIZZA, "pomidor, mozzarella, papryka, oliwki", amount("37.00"), true),
                new MenuItem("Cola 330 ml", MenuCategory.DRINK, "napój gazowany", amount("8.00"), true),
                new MenuItem("Woda mineralna 500 ml", MenuCategory.DRINK, "woda niegazowana", amount("6.00"), true),
                new MenuItem("Lemoniada 400 ml", MenuCategory.DRINK, "cytryna, mięta", amount("10.00"), true),
                new MenuItem("Sos czosnkowy", MenuCategory.SAUCE, "jogurt, czosnek, zioła", amount("4.00"), true),
                new MenuItem("Sos pomidorowy", MenuCategory.SAUCE, "pomidory, bazylia", amount("4.00"), true),
                new MenuItem("Sos ostry", MenuCategory.SAUCE, "papryka chili, pomidory", amount("4.50"), true)));
    }

    private void seedAddons() {
        if (addonRepository.count() > 0) {
            return;
        }

        addonRepository.saveAll(List.of(
                new Addon("Podwójny ser", amount("4.00"), true),
                new Addon("Jalapeno", amount("3.00"), true),
                new Addon("Szynka", amount("5.00"), true),
                new Addon("Pieczarki", amount("3.00"), true),
                new Addon("Rukola", amount("3.50"), true)));
    }

    private void seedCoupons() {
        if (couponRepository.count() > 0) {
            return;
        }

        couponRepository.saveAll(List.of(
                new Coupon("STUDENT15", 15, amount("35.00"), true),
                new Coupon("PIZZA10", 10, amount("50.00"), true),
                new Coupon("OLD20", 20, amount("40.00"), false)));
    }

    private void seedAccounts() {
        seedAccount("customer", "customer@pizzaflow.local", "Customer Test", "500100200", UserRole.CUSTOMER,
                "PizzaFlow!Customer2026");
        seedAccount("cook", "cook@pizzaflow.local", "Cook Test", null, UserRole.COOK,
                "PizzaFlow!Cook2026");
        seedAccount("dispatcher", "dispatcher@pizzaflow.local", "Dispatcher Test", null, UserRole.DISPATCHER,
                "PizzaFlow!Dispatcher2026");
        seedAccount("courier", "courier@pizzaflow.local", "Courier Test", "500400300", UserRole.COURIER,
                "PizzaFlow!Courier2026");
    }

    private void seedAccount(String login, String email, String name, String phone, UserRole role, String rawPassword) {
        if (accountRepository.existsByLoginIgnoreCase(login) || userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }

        User user = new User(name, email, phone);
        new Account(login, passwordEncoder.encode(rawPassword), role, true, user);
        userRepository.save(user);
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }
}
