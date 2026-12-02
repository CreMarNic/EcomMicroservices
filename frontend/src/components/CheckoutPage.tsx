import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
    checkoutCart,
    getApiErrorMessage,
    getCart,
    getCurrentUserId,
    removeCartItem,
    updateCartItem,
    type AuthenticatedUser,
    type Cart,
} from '../api/ecommerceApi';
import './CheckoutPage.css';

type CheckoutPageProps = {
    user?: AuthenticatedUser | null;
    onLogout: () => void;
};

export function CheckoutPage({ user, onLogout }: CheckoutPageProps) {
    const navigate = useNavigate();
    const [cart, setCart] = useState<Cart | null>(null);
    const [loading, setLoading] = useState(true);
    const [placingOrder, setPlacingOrder] = useState(false);
    const [error, setError] = useState('');
    const [updating, setUpdating] = useState(false);

    useEffect(() => {
        loadCart();
    }, []);

    async function loadCart() {
        try {
            setError('');
            setCart(await getCart(getCurrentUserId()));
        } catch (err) {
            setError(getApiErrorMessage(err, 'Could not load cart'));
        } finally {
            setLoading(false);
        }
    }

    async function handleRemoveItem(productId: number) {
        try {
            setCart(await removeCartItem(getCurrentUserId(), productId));
        } catch (err) {
            setError(getApiErrorMessage(err, 'Could not remove cart item'));
        }
    }

    async function handleCheckout() {
        try {
            setError('');
            setPlacingOrder(true);
            const userId = getCurrentUserId();
            await checkoutCart(userId);
            setCart(await getCart(userId));
            navigate('/orders');
        } catch (err) {
            setError(getApiErrorMessage(err, 'Could not place order'));
        } finally {
            setPlacingOrder(false);
        }
    }

    const itemCount = cart?.items.reduce((total, item) => total + item.quantity, 0) ?? 0;
    const itemTotal = Number(cart?.total ?? 0);
    const orderTotal = itemTotal;

    return (
        <>
            <title>Checkout</title>

            <div className="checkout-header">
                <div className="header-content">
                    <div className="checkout-header-left-section">
                        <a href="/">
                            <span className="logo">EcommerceShop</span>
                            <span className="mobile-logo">ES</span>
                        </a>
                    </div>

                    <div className="checkout-header-middle-section">
                        Checkout (<a className="return-to-home-link"
                                     href="/">{itemCount} items</a>)
                    </div>

                    <div className="checkout-header-right-section">
                        <div className="auth-summary">
                            <div className="auth-email">{user?.username ?? 'Unknown user'}</div>
                            <div className="auth-status">Authenticated</div>
                        </div>
                        <button className="logout-button" onClick={onLogout}>
                            Logout
                        </button>
                        <img src="images/icons/checkout-lock-icon.png"/>
                    </div>
                </div>
            </div>

            <div className="checkout-page">
                <div className="page-title">Review your order</div>
                {loading && <div>Loading cart. The demo may take a minute to wake up…</div>}
                {error && <div role="alert">{error} <button onClick={loadCart}>Try again</button></div>}

                {!loading && <div className="checkout-grid">
                    <div className="order-summary">
                        {cart?.items.length === 0 && <div>Your cart is empty.</div>}
                        {cart?.items.map((item) => (
                            <div key={item.id} className="cart-item-container">
                                <div className="delivery-date">
                                    Demo order · No physical delivery
                                </div>

                                <div className="cart-item-details-grid">
                                    <img className="product-image" src={item.imageUrl} alt={item.productName}/>

                                    <div className="cart-item-details">
                                        <div className="product-name">{item.productName}</div>
                                        <div className="product-price">€{Number(item.price).toFixed(2)}</div>
                                        <div className="product-quantity">
                                            <span>
                                                Quantity: <select aria-label={`Quantity for ${item.productName}`} value={item.quantity} disabled={updating || placingOrder}
                                                    onChange={async event => {
                                                        const quantity = Number(event.target.value);
                                                        setUpdating(true); setError('');
                                                        try { setCart(await updateCartItem(getCurrentUserId(), item.productId, quantity)); }
                                                        catch (err) { setError(getApiErrorMessage(err, 'Could not change quantity.')); }
                                                        finally { setUpdating(false); }
                                                    }}>
                                                    {Array.from({length: Math.max(10, item.quantity)}, (_, i) => i + 1).map(q => <option key={q} value={q}>{q}</option>)}
                                                </select>
                                            </span>
                                            <button disabled={updating || placingOrder}
                                                className="delete-quantity-link link-primary"
                                                onClick={() => handleRemoveItem(item.productId)}
                                            >
                                                Remove
                                            </button>
                                        </div>
                                    </div>

                                </div>
                            </div>
                        ))}
                    </div>

                    <div className="payment-summary">
                        <div className="payment-summary-title">
                            Demo order summary
                        </div>

                        <div className="payment-summary-row">
                            <div>Items ({itemCount}):</div>
                            <div className="payment-summary-money">€{itemTotal.toFixed(2)}</div>
                        </div>

                        <div className="payment-summary-row total-row">
                            <div>Order total:</div>
                            <div className="payment-summary-money">€{orderTotal.toFixed(2)}</div>
                        </div>

                        <button
                            className="place-order-button button-primary"
                            onClick={handleCheckout}
                            disabled={itemCount === 0 || placingOrder || updating}
                        >
                            {placingOrder ? 'Placing order...' : 'Place demo order'}
                        </button>
                    </div>
                </div>}
            </div>
        </>
    )
}

