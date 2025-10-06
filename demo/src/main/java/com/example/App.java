package com.example;
import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

import org.flywaydb.core.Flyway;

public class App {

    public static void main(String[] args) {
        // Параметры подключения из файла application.properties
        Properties properties = loadProperties();

        if (properties == null) {
            System.out.println("Не удалось загрузить свойства, работа завершена.");
            return;
        }

        // Параметры подключения к БД
        String dbUrl = properties.getProperty("db.url");
        String dbUser = properties.getProperty("db.user");
        String dbPassword = properties.getProperty("db.password");

        Connection connection = null;

        try {
            // Установление соединения
            connection = DriverManager.getConnection(dbUrl, dbUser, dbPassword);

            // Запуск миграций Flyway
            runMigrations(dbUrl, dbUser, dbPassword);

            // Начинаем новую транзакцию
            connection.setAutoCommit(false);

            // CRUD-операции
            insertProduct(connection, "Новый продукт", new BigDecimal("2000."), 100, "Техника");
            insertCustomer(connection, "Новый", "Клиент", "80012121212", "newclient@example.com");
            createOrder(connection, 2, 4, new Date(System.currentTimeMillis()), 1, 1);
            printRecentOrders(connection);
            updateProduct(connection, 2, new BigDecimal("10.0"), 1);
            deleteCanceledOrders(connection);

            // Если все прошло успешно, подтверждаем транзакцию
            connection.commit();
            System.out.println("Транзакция успешно завершена.");
        } catch (SQLException e) {
            System.out.println("Произошла ошибка: " + e.getMessage());
            e.printStackTrace();
            try {
                if (connection != null && !connection.isClosed()) {
                    // Если ошибки, то откатываем
                    connection.rollback();
                    System.out.println("Транзакция откатилась.");
                }
            } catch (SQLException rollbackEx) {
                System.out.println("Ошибка отката транзакции: " + rollbackEx.getMessage());
            }
        } finally {
            try {
                if (connection != null && !connection.isClosed()) {
                    connection.close();
                }
            } catch (SQLException ex) {
                System.out.println("Ошибка закрытия соединения: " + ex.getMessage());
            }
        }
    }


    // Загружаем свойства из файла настроек
     private static Properties loadProperties() {
        Properties properties = new Properties();
        try (InputStream input = App.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (input == null) {
                System.out.println("Не удалось найти application.properties");
                return null;
            }
            properties.load(input);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
        return properties;
    }
    // Запускаем миграцию 
     private static void runMigrations(String dbUrl, String dbUser, String dbPassword) {
        try {
            Flyway flyway = Flyway.configure().dataSource(dbUrl, dbUser, dbPassword).load();
            flyway.migrate();
            System.out.println("Миграции Flyway успешно выполнены.");

        } catch (Exception e) {
            System.err.println("Ошибка при выполнении миграций: " + e.getMessage());
        }
    }
    // Вставка нового продукта. 
     private static void insertProduct(Connection connection, String description, BigDecimal price, int quantity, String category) throws SQLException {
        String sql = "INSERT INTO product(description, price, quantity, category) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, description);
            statement.setBigDecimal(2, price);
            statement.setInt(3, quantity);
            statement.setString(4, category);
            int rowsAffected = statement.executeUpdate();
            System.out.println("Вставлено " + rowsAffected + " продукт(ов) в таблицу product.");
        }
    }

    // Вставка нового клиента. 
    private static void insertCustomer(Connection connection, String firstName, String lastName, String phone, String email) throws SQLException {
        String sql = "INSERT INTO customer(first_name, last_name, phone, email) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, firstName);
            statement.setString(2, lastName);
            statement.setString(3, phone);
            statement.setString(4, email);
            int rowsAffected = statement.executeUpdate();
            System.out.println("Вставлено " + rowsAffected + " клиент(ов) в таблицу customer.");
        }
    }

    // Создаем заказ 
    private static void createOrder(Connection connection, int productId, int customerId, Date orderDate, int quantity, int statusId) throws SQLException {
        String sql = "INSERT INTO orders (product_id, customer_id, order_date, quantity, status_id) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, productId);
            statement.setInt(2, customerId);
            statement.setDate(3, orderDate);
            statement.setInt(4, quantity);
            statement.setInt(5, statusId);
            int rowsAffected = statement.executeUpdate();
            System.out.println("Создано " + rowsAffected + " заказ(ов) в таблице orders.");
        }
    }

    //Выведем 5 посл заказов
    private static void printRecentOrders(Connection connection) throws SQLException {
        String query = "SELECT o.id AS order_id, o.order_date, p.description AS product_description, " +
                       "c.first_name || ' ' || c.last_name AS customer_name " +
                       "FROM orders o JOIN product p ON o.product_id = p.id " +
                       "JOIN customer c ON o.customer_id = c.id " +
                       "ORDER BY o.order_date DESC LIMIT 5";

        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(query)) {
            System.out.println("Последние 5 заказов:");

            while (resultSet.next()) {
                System.out.printf("Order ID: %d, Date: %s, Product: %s, Customer: %s%n",
                        resultSet.getInt("order_id"),
                        resultSet.getDate("order_date"),
                        resultSet.getString("product_description"),
                        resultSet.getString("customer_name"));
            }
        }
    }

    //Обновление цены и кол-ва
    private static void updateProduct(Connection connection, int productId, BigDecimal priceMultiplier, int quantityDecrease) throws SQLException {
        String sql = "UPDATE product SET price = price * ?, quantity = quantity - ? WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, priceMultiplier);
            statement.setInt(2, quantityDecrease);
            statement.setInt(3, productId);
            int rowsAffected = statement.executeUpdate();
            System.out.println("Обновлено " + rowsAffected + " продукт(ов) в таблице product.");
        }
    }

    // Удаляем отмененные (тестовые) заказы
    private static void deleteCanceledOrders(Connection connection) throws SQLException {
        String sql = "DELETE FROM orders WHERE status_id = (SELECT id FROM order_status WHERE status_name = 'Отменен')";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int rowsAffected = statement.executeUpdate();
            System.out.println("Удалено " + rowsAffected + " отмененных заказов из таблицы order.");
        }
    }

        
    
}