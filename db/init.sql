CREATE TABLE IF NOT EXISTS items (
    id SERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    category VARCHAR(50) NOT NULL,
    price NUMERIC(10, 2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO items (name, category, price) VALUES
    ('Mechanical Keyboard', 'Hardware', 129.99),
    ('Noise-Canceling Headphones', 'Audio', 249.50),
    ('USB-C Docking Station', 'Accessories', 89.00),
    ('4K Monitor', 'Displays', 399.99);
